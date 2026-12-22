import assert from "node:assert/strict";
import test from "node:test";
import worker from "../src/index.js";
import {
  FALLBACK_RETOUCH_MODEL,
  GEMINI_VISION_MODELS,
  PRIMARY_RETOUCH_MODEL,
  PRIMARY_VISION_MODEL,
  splitBase64Image,
} from "../src/providers.js";

const SAMPLE_B64 = Buffer.from([0xff, 0xd8, 0xff, 0xd9]).toString("base64");

function makeRequest(path, body, headers = {}) {
  return new Request(`https://tienda-kids-studio-ai.my-store-app.workers.dev${path}`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "X-Studio-App": "tienda-kids-studio",
      ...headers,
    },
    body: typeof body === "string" ? body : JSON.stringify(body),
  });
}

test("splitBase64Image strips data URL prefix and detects mimeType", () => {
  assert.deepEqual(splitBase64Image(`data:image/png;base64,${SAMPLE_B64}`), {
    mimeType: "image/png",
    data: SAMPLE_B64,
    dataUrl: `data:image/png;base64,${SAMPLE_B64}`,
  });

  assert.deepEqual(splitBase64Image(SAMPLE_B64), {
    mimeType: "image/jpeg",
    data: SAMPLE_B64,
    dataUrl: `data:image/jpeg;base64,${SAMPLE_B64}`,
  });
});

test("retouch-garment uses flux-2-klein-4b as primary model", async () => {
  const calls = [];
  const env = {
    AI: {
      async run(model) {
        calls.push(model);
        return { image: "A".repeat(128) };
      },
    },
  };

  const res = await worker.fetch(
    makeRequest("/api/retouch-garment", { imageBase64: SAMPLE_B64, width: 768, height: 768 }),
    env,
  );
  const json = await res.json();

  assert.equal(res.status, 200);
  assert.equal(PRIMARY_RETOUCH_MODEL, "@cf/black-forest-labs/flux-2-klein-4b");
  assert.equal(FALLBACK_RETOUCH_MODEL, "@cf/black-forest-labs/flux-2-klein-9b");
  assert.deepEqual(calls, ["@cf/black-forest-labs/flux-2-klein-4b"]);
  assert.equal(json.model, "@cf/black-forest-labs/flux-2-klein-4b");
  assert.equal(json.imageBase64.length, 128);
});

test("retouch-garment stops immediately on 4006 quota error without trying fallback", async () => {
  const calls = [];
  const env = {
    AI: {
      async run(model) {
        calls.push(model);
        throw new Error("4006: you have used up your daily free allocation of 10,000 neurons");
      },
    },
  };

  const res = await worker.fetch(
    makeRequest("/api/retouch-garment", { imageBase64: SAMPLE_B64, width: 768, height: 768 }),
    env,
  );
  const json = await res.json();

  assert.equal(res.status, 429);
  assert.equal(json.error, "daily_quota_reached");
  assert.deepEqual(calls, [PRIMARY_RETOUCH_MODEL]);
});

test("retouch-garment returns 422 when content is flagged", async () => {
  const env = {
    AI: {
      async run() {
        throw new Error("3030: Image flagged by safety filter");
      },
    },
  };

  const res = await worker.fetch(
    makeRequest("/api/retouch-garment", { imageBase64: SAMPLE_B64, width: 512, height: 512 }),
    env,
  );
  const json = await res.json();

  assert.equal(res.status, 422);
  assert.equal(json.error, "content_flagged");
});

test("describe-garment uses Gemini Free first and consumes zero Cloudflare neurons", async () => {
  const cfCalls = [];
  const geminiUrls = [];
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async (url) => {
    geminiUrls.push(String(url));
    return new Response(
      JSON.stringify({
        candidates: [
          {
            content: {
              parts: [{ text: '{"description":"Polo verde de algodón suave, ideal para el día a día."}' }],
            },
          },
        ],
      }),
      { status: 200, headers: { "Content-Type": "application/json" } },
    );
  };

  try {
    const env = {
      GEMINI_API_KEY: "test-secret-key",
      AI: {
        async run(model) {
          cfCalls.push(model);
          throw new Error("should not call CF AI when Gemini succeeds");
        },
      },
    };

    const res = await worker.fetch(
      makeRequest("/api/describe-garment", { imageBase64: SAMPLE_B64, category: "CHRISTMAS" }),
      env,
    );
    const json = await res.json();

    assert.equal(res.status, 200);
    assert.equal(cfCalls.length, 0);
    assert.equal(geminiUrls.length, 1);
    assert.ok(geminiUrls[0].includes(GEMINI_VISION_MODELS[0]));
    assert.equal(json.model, `gemini:${GEMINI_VISION_MODELS[0]}`);
    assert.equal(json.description, "Polo verde de algodón suave, ideal para el día a día.");
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("describe-garment falls back to Cloudflare Vision when Gemini fails and never leaks API key", async () => {
  const cfCalls = [];
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async () =>
    new Response(JSON.stringify({ error: { message: "temporary overload" } }), { status: 503 });

  try {
    const env = {
      GEMINI_API_KEY: "super-secret-value-123",
      AI: {
        async run(model) {
          cfCalls.push(model);
          return { response: '{"description":"Conjunto infantil fresco de algodón."}' };
        },
      },
    };

    const res = await worker.fetch(
      makeRequest("/api/describe-garment", { imageBase64: SAMPLE_B64 }),
      env,
    );
    const json = await res.json();

    assert.equal(res.status, 200);
    assert.deepEqual(cfCalls, [PRIMARY_VISION_MODEL]);
    assert.equal(json.model, PRIMARY_VISION_MODEL);
    assert.equal(json.description, "Conjunto infantil fresco de algodón.");
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("describe-garment classifies Cloudflare 4006 as 429 daily_quota_reached without leaking key", async () => {
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async () => new Response("rate limited", { status: 429 });

  try {
    const env = {
      GEMINI_API_KEY: "do-not-leak-me",
      AI: {
        async run() {
          throw new Error("4006: you have used up your daily free allocation of 10,000 neurons");
        },
      },
    };

    const res = await worker.fetch(
      makeRequest("/api/describe-garment", { imageBase64: SAMPLE_B64 }),
      env,
    );
    const json = await res.json();

    assert.equal(res.status, 429);
    assert.equal(json.error, "daily_quota_reached");
    assert.ok(!String(json.detail).includes("do-not-leak-me"));
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("unauthorized client and payload bounds are rejected before calling providers", async () => {
  const env = {
    AI: {
      async run() {
        throw new Error("should not be called");
      },
    },
  };

  const unauthRes = await worker.fetch(
    makeRequest("/api/retouch-garment", { imageBase64: SAMPLE_B64 }, { "X-Studio-App": "other" }),
    env,
  );
  assert.equal(unauthRes.status, 403);

  const missingImgRes = await worker.fetch(
    makeRequest("/api/describe-garment", { imageBase64: "   " }),
    env,
  );
  assert.equal(missingImgRes.status, 400);
});

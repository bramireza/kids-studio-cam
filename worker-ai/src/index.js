import {
  FALLBACK_RETOUCH_MODEL,
  GEMINI_VISION_MODELS,
  PRIMARY_RETOUCH_MODEL,
  PRIMARY_VISION_MODEL,
  decodeBase64ToBytes,
  isFlaggedError,
  isQuotaError,
  runCloudflareVision,
  runGeminiVision,
  runRetouchModel,
  splitBase64Image,
} from "./providers.js";

const MAX_DESCRIBE_BYTES = 600_000;
const MAX_RETOUCH_BYTES = 1_500_000;

const SEASON_NOTES = {
  CHRISTMAS: " Es para temporada de Navidad.",
  NEW_YEAR: " Es para temporada de Año Nuevo.",
};

function jsonResponse(payload, status = 200) {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
    },
  });
}

async function parseImagePayload(request, maxBytes) {
  const contentLength = Number(request.headers.get("content-length") || "0");
  if (contentLength > maxBytes) {
    return { errorResponse: jsonResponse({ error: "payload_too_large" }, 413) };
  }

  let rawBody;
  try {
    rawBody = await request.text();
  } catch (err) {
    console.warn("parseImagePayload body read failed:", err?.message || err);
    return { errorResponse: jsonResponse({ error: "invalid_body" }, 400) };
  }
  if (rawBody.length > maxBytes) {
    return { errorResponse: jsonResponse({ error: "payload_too_large" }, 413) };
  }

  let payload;
  try {
    payload = JSON.parse(rawBody);
  } catch (err) {
    console.warn("parseImagePayload JSON parse failed:", err?.message || err);
    return { errorResponse: jsonResponse({ error: "invalid_json" }, 400) };
  }

  const rawImage = typeof payload?.imageBase64 === "string" ? payload.imageBase64.trim() : "";
  if (!rawImage) {
    return { errorResponse: jsonResponse({ error: "missing_image" }, 400) };
  }

  return { payload, rawImage };
}

async function tryGeminiDescribe({ apiKey, image, userHint, errors }) {
  if (!apiKey) return null;
  for (const model of GEMINI_VISION_MODELS) {
    try {
      const parsed = await runGeminiVision({ apiKey, model, image, userHint });
      if (parsed) {
        return { title: parsed.title, description: parsed.description, model: `gemini:${model}` };
      }
      errors.push(`gemini:${model}: unparseable_output`);
    } catch (err) {
      const msg = String(err?.message || "unknown_error");
      console.warn(`Gemini vision error (${model}):`, msg);
      errors.push(`gemini:${model}: ${msg}`);
    }
  }
  return null;
}

async function handleDescribe(request, env) {
  const { payload, rawImage, errorResponse } = await parseImagePayload(request, MAX_DESCRIBE_BYTES);
  if (errorResponse) return errorResponse;

  const image = splitBase64Image(rawImage);
  const category = typeof payload.category === "string" ? payload.category : "";
  const seasonNote = SEASON_NOTES[category] || "";
  const userHint = `Describe esta prenda infantil para catálogo de WhatsApp.${seasonNote} Responde solo el JSON.`;

  const errors = [];
  const geminiResult = await tryGeminiDescribe({
    apiKey: env.GEMINI_API_KEY,
    image,
    userHint,
    errors,
  });
  if (geminiResult) {
    return jsonResponse(geminiResult);
  }

  let quotaHit = false;
  if (env.AI) {
    try {
      const parsed = await runCloudflareVision({
        env,
        model: PRIMARY_VISION_MODEL,
        dataUrl: image.dataUrl,
        userHint,
      });
      if (parsed) {
        return jsonResponse({
          title: parsed.title,
          description: parsed.description,
          model: PRIMARY_VISION_MODEL,
        });
      }
      errors.push(`${PRIMARY_VISION_MODEL}: unparseable_output`);
    } catch (err) {
      const msg = String(err?.message || "unknown_error");
      console.warn(`Cloudflare vision error (${PRIMARY_VISION_MODEL}):`, msg);
      quotaHit = isQuotaError(msg);
      errors.push(`${PRIMARY_VISION_MODEL}: ${msg}`);
    }
  }

  if (quotaHit) {
    return jsonResponse({ error: "daily_quota_reached", detail: errors.join(" | ") }, 429);
  }
  return jsonResponse({ error: "ai_unavailable", detail: errors.join(" | ") }, 502);
}

async function handleRetouch(request, env) {
  const { payload, rawImage, errorResponse } = await parseImagePayload(request, MAX_RETOUCH_BYTES);
  if (errorResponse) return errorResponse;

  const width = Math.min(1024, Math.max(512, Math.round((Number(payload.width) || 768) / 16) * 16));
  const height = Math.min(1024, Math.max(512, Math.round((Number(payload.height) || 768) / 16) * 16));

  let imageBytes;
  try {
    imageBytes = decodeBase64ToBytes(rawImage);
  } catch (err) {
    console.warn("handleRetouch base64 decode failed:", err?.message || err);
    return jsonResponse({ error: "invalid_base64" }, 400);
  }

  let flaggedCount = 0;
  let quotaHit = false;
  const errors = [];
  for (const model of [PRIMARY_RETOUCH_MODEL, FALLBACK_RETOUCH_MODEL]) {
    try {
      const resultBase64 = await runRetouchModel({ env, model, imageBytes, width, height });
      if (resultBase64) {
        return jsonResponse({ imageBase64: resultBase64, model });
      }
      errors.push(`${model}: empty_image`);
    } catch (err) {
      const msg = String(err?.message || "unknown_error");
      console.warn(`Cloudflare retouch error (${model}):`, msg);
      errors.push(`${model}: ${msg}`);
      if (isQuotaError(msg)) {
        quotaHit = true;
        break;
      }
      if (isFlaggedError(msg)) {
        flaggedCount++;
      }
    }
  }

  if (quotaHit) {
    return jsonResponse({ error: "daily_quota_reached", detail: errors.join(" | ") }, 429);
  }
  if (flaggedCount > 0) {
    return jsonResponse({ error: "content_flagged", detail: errors.join(" | ") }, 422);
  }
  return jsonResponse({ error: "ai_unavailable", detail: errors.join(" | ") }, 502);
}

const ROUTES = {
  "/api/retouch-garment": handleRetouch,
  "/api/describe-garment": handleDescribe,
};

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (request.method === "GET" && url.pathname === "/health") {
      return jsonResponse({
        ok: true,
        service: "tienda-kids-studio-ai",
        endpoints: ["describe-garment", "retouch-garment"],
      });
    }

    const handler = ROUTES[url.pathname];
    if (!handler) {
      return jsonResponse({ error: "not_found" }, 404);
    }

    if (request.method !== "POST") {
      return jsonResponse({ error: "method_not_allowed" }, 405);
    }

    if (request.headers.get("X-Studio-App") !== "tienda-kids-studio") {
      return jsonResponse({ error: "unauthorized_client" }, 403);
    }

    return handler(request, env);
  },
};

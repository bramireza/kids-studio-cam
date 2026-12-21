const MAX_DESCRIBE_BYTES = 600_000;
const MAX_RETOUCH_BYTES = 1_500_000;
const PRIMARY_VISION_MODEL = "@cf/meta/llama-4-scout-17b-16e-instruct";
const FALLBACK_VISION_MODEL = "@cf/google/gemma-3-12b-it";
const PRIMARY_RETOUCH_MODEL = "@cf/black-forest-labs/flux-2-klein-9b";
const FALLBACK_RETOUCH_MODEL = "@cf/black-forest-labs/flux-2-dev";

const SYSTEM_PROMPT = `Eres una experta asesora de ventas de una tienda familiar de ropa infantil en Perú.
Analiza la foto de la prenda de niño/niña y responde ÚNICAMENTE con un objeto JSON válido con exactamente una clave:
- "description": una sola descripción corta, clara y vendedora para WhatsApp que indique qué prenda es, sus colores o detalles reales que ves en la foto y por qué les encantará (comodidad, estilo o uso). Máximo 180 caracteres, 1 o 2 frases cortas, en español neutro (tú/ustedes, nunca voseo), máximo 1 emoji sutil, sin inventar tallas ni precios ni mencionar fondos o marcas.

Ejemplo: {"description": "Conjunto de buzo verde menta con osito bordado y pantalón beige. Súper suave, cómodo y ideal para todos los días."}

No agregues texto fuera del JSON ni bloques de código markdown.`;

const RETOUCH_PROMPT = `Edit image 0: professional boutique catalog product retouch. Preserve the exact same garment shape, exact printed artwork, exact colors, and exact studio background unchanged. Steam-press all fabric wrinkles and fold creases completely smooth into crisp neat cotton, cleanly remove any hanging cardboard price tags or metal hanger hooks, brighten whites and enrich natural fabric colors with even studio softbox lighting and a gentle realistic contact shadow.`;

function jsonResponse(payload, status = 200) {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
    },
  });
}

function cleanText(value, maxLen) {
  if (typeof value !== "string") return "";
  return value
    .replace(/\s+/g, " ")
    .replace(/^["'«]+|["'»]+$/g, "")
    .trim()
    .slice(0, maxLen)
    .trim();
}

function parseModelJson(rawText) {
  if (typeof rawText !== "string") return null;
  const trimmed = rawText.trim();
  const fencedMatch = trimmed.match(/```(?:json)?\s*([\s\S]*?)```/i);
  const candidate = fencedMatch ? fencedMatch[1].trim() : trimmed;
  const start = candidate.indexOf("{");
  const end = candidate.lastIndexOf("}");
  if (start < 0 || end <= start) return null;

  try {
    const parsed = JSON.parse(candidate.slice(start, end + 1));
    const description = cleanText(parsed.description || parsed.title, 220);
    if (!description) return null;
    return { title: "", description };
  } catch {
    return null;
  }
}

function extractTextFromAiOutput(result) {
  if (!result) return "";
  if (typeof result === "string") return result;
  if (typeof result.response === "string") return result.response;
  if (typeof result.response === "object" && result.response !== null) {
    return JSON.stringify(result.response);
  }
  const choiceContent = result.choices?.[0]?.message?.content;
  if (typeof choiceContent === "string") return choiceContent;
  return "";
}

async function runVisionModel(env, model, dataUrl, userHint) {
  const messages = [
    { role: "system", content: SYSTEM_PROMPT },
    {
      role: "user",
      content: [
        { type: "text", text: userHint },
        { type: "image_url", image_url: { url: dataUrl } },
      ],
    },
  ];
  const output = await env.AI.run(model, {
    messages,
    max_tokens: 220,
    temperature: 0.4,
  });
  return parseModelJson(extractTextFromAiOutput(output));
}

function decodeBase64ToBytes(rawBase64) {
  const stripped = rawBase64.includes(",") ? rawBase64.split(",").pop() : rawBase64;
  const binary = atob(stripped);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

function bytesToBase64(bytes) {
  let binary = "";
  const chunk = 0x8000;
  for (let i = 0; i < bytes.length; i += chunk) {
    binary += String.fromCharCode(...bytes.subarray(i, i + chunk));
  }
  return btoa(binary);
}

async function runRetouchModel(env, model, imageBytes, width, height) {
  const form = new FormData();
  form.append("prompt", RETOUCH_PROMPT);
  form.append("width", String(width));
  form.append("height", String(height));
  form.append("input_image_0", new Blob([imageBytes], { type: "image/jpeg" }), "garment.jpg");

  const formResp = new Response(form);
  const out = await env.AI.run(model, {
    multipart: {
      body: formResp.body,
      contentType: formResp.headers.get("content-type"),
    },
  });

  if (out && typeof out.image === "string" && out.image.length > 100) {
    return out.image;
  }
  if (out instanceof ArrayBuffer) {
    return bytesToBase64(new Uint8Array(out));
  }
  if (out instanceof Uint8Array) {
    return bytesToBase64(out);
  }
  if (out instanceof ReadableStream) {
    const buf = await new Response(out).arrayBuffer();
    return bytesToBase64(new Uint8Array(buf));
  }
  return null;
}

async function handleDescribe(request, env) {
  const contentLength = Number(request.headers.get("content-length") || "0");
  if (contentLength > MAX_DESCRIBE_BYTES) {
    return jsonResponse({ error: "payload_too_large" }, 413);
  }

  let rawBody;
  try {
    rawBody = await request.text();
  } catch {
    return jsonResponse({ error: "invalid_body" }, 400);
  }
  if (rawBody.length > MAX_DESCRIBE_BYTES) {
    return jsonResponse({ error: "payload_too_large" }, 413);
  }

  let payload;
  try {
    payload = JSON.parse(rawBody);
  } catch {
    return jsonResponse({ error: "invalid_json" }, 400);
  }

  const rawImage = typeof payload.imageBase64 === "string" ? payload.imageBase64.trim() : "";
  if (!rawImage) {
    return jsonResponse({ error: "missing_image" }, 400);
  }

  const dataUrl = rawImage.startsWith("data:image/")
    ? rawImage
    : `data:image/jpeg;base64,${rawImage}`;

  const category = typeof payload.category === "string" ? payload.category : "";
  const seasonNote = category === "CHRISTMAS"
    ? " Es para temporada de Navidad."
    : category === "NEW_YEAR"
      ? " Es para temporada de Año Nuevo."
      : "";
  const userHint = `Describe esta prenda infantil para catálogo de WhatsApp.${seasonNote} Responde solo el JSON.`;

  const errors = [];
  for (const model of [PRIMARY_VISION_MODEL, FALLBACK_VISION_MODEL]) {
    try {
      const parsed = await runVisionModel(env, model, dataUrl, userHint);
      if (parsed) {
        return jsonResponse({
          title: parsed.title,
          description: parsed.description,
          model,
        });
      }
      errors.push(`${model}: unparseable_output`);
    } catch (err) {
      errors.push(`${model}: ${err?.message || "unknown_error"}`);
    }
  }
  return jsonResponse({ error: "ai_unavailable", detail: errors.join(" | ") }, 502);
}

async function handleRetouch(request, env) {
  const contentLength = Number(request.headers.get("content-length") || "0");
  if (contentLength > MAX_RETOUCH_BYTES) {
    return jsonResponse({ error: "payload_too_large" }, 413);
  }

  let rawBody;
  try {
    rawBody = await request.text();
  } catch {
    return jsonResponse({ error: "invalid_body" }, 400);
  }
  if (rawBody.length > MAX_RETOUCH_BYTES) {
    return jsonResponse({ error: "payload_too_large" }, 413);
  }

  let payload;
  try {
    payload = JSON.parse(rawBody);
  } catch {
    return jsonResponse({ error: "invalid_json" }, 400);
  }

  const rawImage = typeof payload.imageBase64 === "string" ? payload.imageBase64.trim() : "";
  if (!rawImage) {
    return jsonResponse({ error: "missing_image" }, 400);
  }

  const width = Math.min(1024, Math.max(512, Math.round((Number(payload.width) || 768) / 16) * 16));
  const height = Math.min(1024, Math.max(512, Math.round((Number(payload.height) || 768) / 16) * 16));

  let imageBytes;
  try {
    imageBytes = decodeBase64ToBytes(rawImage);
  } catch {
    return jsonResponse({ error: "invalid_base64" }, 400);
  }

  let flaggedCount = 0;
  let quotaHit = false;
  const errors = [];
  for (const model of [PRIMARY_RETOUCH_MODEL, FALLBACK_RETOUCH_MODEL]) {
    try {
      const resultBase64 = await runRetouchModel(env, model, imageBytes, width, height);
      if (resultBase64) {
        return jsonResponse({
          imageBase64: resultBase64,
          model,
        });
      }
      errors.push(`${model}: empty_image`);
    } catch (err) {
      const msg = String(err?.message || "unknown_error");
      if (msg.includes("4006") || msg.toLowerCase().includes("free allocation")) {
        quotaHit = true;
        errors.push(`${model}: ${msg}`);
        break;
      }
      if (msg.includes("3030") || msg.toLowerCase().includes("flagged")) {
        flaggedCount++;
      }
      errors.push(`${model}: ${msg}`);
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

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (request.method === "GET" && url.pathname === "/health") {
      return jsonResponse({ ok: true, service: "tienda-kids-studio-ai", endpoints: ["describe-garment", "retouch-garment"] });
    }

    if (url.pathname !== "/api/describe-garment" && url.pathname !== "/api/retouch-garment") {
      return jsonResponse({ error: "not_found" }, 404);
    }

    if (request.method !== "POST") {
      return jsonResponse({ error: "method_not_allowed" }, 405);
    }

    if (request.headers.get("X-Studio-App") !== "tienda-kids-studio") {
      return jsonResponse({ error: "unauthorized_client" }, 403);
    }

    if (url.pathname === "/api/retouch-garment") {
      return handleRetouch(request, env);
    }
    return handleDescribe(request, env);
  },
};

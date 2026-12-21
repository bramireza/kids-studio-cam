const MAX_BODY_BYTES = 600_000;
const PRIMARY_MODEL = "@cf/meta/llama-4-scout-17b-16e-instruct";
const FALLBACK_MODEL = "@cf/google/gemma-3-12b-it";

const SYSTEM_PROMPT = `Eres una experta asesora de ventas de una tienda familiar de ropa infantil en Perú.
Analiza la foto de la prenda de niño/niña y responde ÚNICAMENTE con un objeto JSON válido con exactamente dos claves:
- "title": nombre corto, preciso y atractivo de la prenda (máximo 55 caracteres, sin emojis, en español neutro). Ejemplo: "Conjunto buzo verde menta con osito y pantalón beige".
- "description": 1 o 2 frases cortas, cálidas y vendedoras para WhatsApp destacando detalles reales que ves en la foto (colores, diseño, estampado, comodidad o ocasión de uso). Máximo 160 caracteres, en español neutro (tú/ustedes, nunca voseo), máximo 1 emoji sutil, sin inventar tallas ni precios ni mencionar fondos o marcas.

No agregues texto fuera del JSON ni bloques de código markdown.`;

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
    const title = cleanText(parsed.title, 70);
    const description = cleanText(parsed.description, 220);
    if (!title && !description) return null;
    return { title, description };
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

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (request.method === "GET" && url.pathname === "/health") {
      return jsonResponse({ ok: true, service: "tienda-kids-studio-ai" });
    }

    if (url.pathname !== "/api/describe-garment") {
      return jsonResponse({ error: "not_found" }, 404);
    }

    if (request.method !== "POST") {
      return jsonResponse({ error: "method_not_allowed" }, 405);
    }

    if (request.headers.get("X-Studio-App") !== "tienda-kids-studio") {
      return jsonResponse({ error: "unauthorized_client" }, 403);
    }

    const contentLength = Number(request.headers.get("content-length") || "0");
    if (contentLength > MAX_BODY_BYTES) {
      return jsonResponse({ error: "payload_too_large" }, 413);
    }

    let rawBody;
    try {
      rawBody = await request.text();
    } catch {
      return jsonResponse({ error: "invalid_body" }, 400);
    }

    if (rawBody.length > MAX_BODY_BYTES) {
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
    for (const model of [PRIMARY_MODEL, FALLBACK_MODEL]) {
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
  },
};

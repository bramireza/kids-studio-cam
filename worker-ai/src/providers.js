export const GEMINI_VISION_MODELS = [
  "gemini-3.5-flash-lite",
  "gemini-flash-lite-latest",
];
export const PRIMARY_VISION_MODEL = "@cf/meta/llama-4-scout-17b-16e-instruct";
export const PRIMARY_RETOUCH_MODEL = "@cf/black-forest-labs/flux-2-klein-4b";
export const FALLBACK_RETOUCH_MODEL = "@cf/black-forest-labs/flux-2-klein-9b";

const GEMINI_API_BASE = "https://generativelanguage.googleapis.com/v1beta/models";
const GEMINI_TIMEOUT_MS = 20_000;

export const SYSTEM_PROMPT = `Eres una experta asesora de ventas de una tienda familiar de ropa infantil en Perú.
Analiza la foto de la prenda de niño/niña y responde ÚNICAMENTE con un objeto JSON válido con exactamente una clave:
- "description": una sola descripción corta, clara y vendedora para WhatsApp que indique qué prenda es, sus colores o detalles reales que ves en la foto y por qué les encantará (comodidad, estilo o uso). Máximo 180 caracteres, 1 o 2 frases cortas, en español neutro (tú/ustedes, nunca voseo), máximo 1 emoji sutil, sin inventar tallas ni precios ni mencionar fondos o marcas.

Ejemplo: {"description": "Conjunto de buzo verde menta con osito bordado y pantalón beige. Súper suave, cómodo y ideal para todos los días."}

No agregues texto fuera del JSON ni bloques de código markdown.`;

export const RETOUCH_PROMPT = `Edit image 0: professional boutique catalog product retouch. Preserve the exact same garment shape, exact printed artwork, exact colors, and exact studio background unchanged. Steam-press all fabric wrinkles and fold creases completely smooth into crisp neat cotton, cleanly remove any hanging cardboard price tags or metal hanger hooks, brighten whites and enrich natural fabric colors with even studio softbox lighting and a gentle realistic contact shadow.`;

export function isQuotaError(message) {
  const normalized = String(message || "").toLowerCase();
  return normalized.includes("4006") || normalized.includes("free allocation");
}

export function isFlaggedError(message) {
  const normalized = String(message || "").toLowerCase();
  return normalized.includes("3030") || normalized.includes("flagged");
}

export function splitBase64Image(rawImage) {
  const match = rawImage.match(/^data:(image\/[a-z0-9.+-]+);base64,([\s\S]+)$/i);
  if (match) {
    return { mimeType: match[1].toLowerCase(), data: match[2], dataUrl: rawImage };
  }
  return {
    mimeType: "image/jpeg",
    data: rawImage,
    dataUrl: `data:image/jpeg;base64,${rawImage}`,
  };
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

export function parseModelJson(rawText) {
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
  } catch (err) {
    console.warn("parseModelJson failed:", err?.message || err);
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
  return typeof choiceContent === "string" ? choiceContent : "";
}

export function decodeBase64ToBytes(rawBase64) {
  const { data } = splitBase64Image(rawBase64);
  const binary = atob(data);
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

export async function runGeminiVision({ apiKey, model, image, userHint }) {
  const response = await fetch(`${GEMINI_API_BASE}/${encodeURIComponent(model)}:generateContent`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "x-goog-api-key": apiKey,
    },
    signal: AbortSignal.timeout(GEMINI_TIMEOUT_MS),
    body: JSON.stringify({
      systemInstruction: { parts: [{ text: SYSTEM_PROMPT }] },
      contents: [
        {
          role: "user",
          parts: [
            { text: userHint },
            { inlineData: { mimeType: image.mimeType, data: image.data } },
          ],
        },
      ],
      generationConfig: {
        temperature: 0.4,
        maxOutputTokens: 220,
        responseMimeType: "application/json",
      },
    }),
  });

  if (!response.ok) {
    const errText = await response.text().catch(() => "");
    throw new Error(`HTTP_${response.status}:${errText.slice(0, 140)}`);
  }

  const payload = await response.json();
  const parts = payload?.candidates?.[0]?.content?.parts || [];
  const rawText = parts.map((part) => part?.text || "").join("\n");
  return parseModelJson(rawText);
}

export async function runCloudflareVision({ env, model, dataUrl, userHint }) {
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

export async function runRetouchModel({ env, model, imageBytes, width, height }) {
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

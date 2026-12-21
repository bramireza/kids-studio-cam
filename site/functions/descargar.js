const PART_COUNT = 1;
const APK_BYTES = 4019097;

export async function onRequestGet(context) {
  const origin = new URL(context.request.url).origin;
  const headers = new Headers({
    "Content-Type": "application/vnd.android.package-archive",
    "Content-Disposition": 'attachment; filename="tienda-kids-studio.apk"',
    "Cache-Control": "no-store",
  });

  if (PART_COUNT === 1) {
    const partResponse = await context.env.ASSETS.fetch(new Request(`${origin}/parts/apk-0`));
    if (!partResponse.ok) {
      return new Response("APK part not found", { status: 404 });
    }
    if (APK_BYTES > 0) {
      headers.set("Content-Length", String(APK_BYTES));
    }
    return new Response(partResponse.body, { status: 200, headers });
  }

  const { readable, writable } = new FixedLengthStream(APK_BYTES);
  headers.set("Content-Length", String(APK_BYTES));

  const streamPromise = (async () => {
    const writer = writable.getWriter();
    try {
      for (let i = 0; i < PART_COUNT; i++) {
        const res = await context.env.ASSETS.fetch(new Request(`${origin}/parts/apk-${i}`));
        if (!res.ok || !res.body) {
          throw new Error(`Missing APK chunk apk-${i}`);
        }
        const reader = res.body.getReader();
        while (true) {
          const { done, value } = await reader.read();
          if (done) break;
          await writer.write(value);
        }
      }
      await writer.close();
    } catch (err) {
      await writer.abort(err);
    }
  })();

  context.waitUntil(streamPromise);
  return new Response(readable, { status: 200, headers });
}

export function readerBackgroundImage(settings) {
  const id = settings?.backgroundImageId;
  if (typeof id !== "string" || !/^[a-f0-9]{64}\.jpg$/.test(id)) return null;
  const veil = settings.isDark ? "rgba(0,0,0,.82)" : "rgba(255,255,255,.86)";
  return `linear-gradient(${veil},${veil}),url("https://appassets.androidplatform.net/reader-backgrounds/${id}")`;
}

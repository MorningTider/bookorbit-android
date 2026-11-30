import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
const source = await readFile(new URL("../app/src/main/assets/reader/reader-background.js", import.meta.url), "utf8");
const { readerBackgroundImage } = await import(`data:text/javascript;base64,${Buffer.from(source).toString("base64")}`);
const id = "a".repeat(64) + ".jpg";
test("custom backgrounds use the private asset loader and readable light or dark overlays", () => {
  const light = readerBackgroundImage({ backgroundImageId: id, isDark: false });
  const dark = readerBackgroundImage({ backgroundImageId: id, isDark: true });
  assert.match(light, /https:\/\/appassets.androidplatform.net\/reader-backgrounds\/[a-f0-9]{64}\.jpg/);
  assert.match(light, /255,255,255/);
  assert.match(dark, /rgba\(0,0,0/);
});
test("missing or hostile image identifiers cannot request arbitrary files or URLs", () => {
  for (const backgroundImageId of [null, "", "../secret.jpg", "https://example.com/a.jpg", id+"?token=abc", '";color:red', "x".repeat(64)+".jpg"]) {
    assert.equal(readerBackgroundImage({backgroundImageId}), null);
  }
});

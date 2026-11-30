import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
const source = await readFile(new URL("../app/src/main/assets/reader/reader-chapter-count.js", import.meta.url), "utf8");
const { countChapterUnits, createChapterCounter, chapterText } = await import(`data:text/javascript;base64,${Buffer.from(source).toString("base64")}`);

test("counts CJK code points and language words without punctuation or ruby duplication", () => {
  assert.equal(countChapterUnits("凡人修仙传：第一章。"), 8);
  assert.equal(countChapterUnits("It's a reader’s chapter, 2026."), 5);
  assert.equal(countChapterUnits("中文 and English，三人。"), 6);
  assert.equal(countChapterUnits("𠀀𠀁，😀"), 2);
  assert.equal(countChapterUnits(""), 0);
  assert.equal(countChapterUnits(null), 0);
});
test("only counts a rendered chapter once and keeps documents independent", () => {
  let reads = 0;
  const counter = createChapterCounter(doc => { reads++; return doc.text; });
  const one = { body: {}, text: "第一章" };
  const two = { body: {}, text: "第二章 内容" };
  assert.equal(counter(null), null);
  assert.equal(counter({}), null);
  assert.equal(counter(one), 3);
  assert.equal(counter(one), 3);
  assert.equal(counter(two), 5);
  assert.equal(reads, 2);
});
test("keeps inline words together, separates blocks, and excludes hidden and ruby text", () => {
  const element = (tagName, hidden = false) => ({nodeType: 1, tagName, closest: () => hidden});
  const text = (value, parent) => ({nodeType: 3, nodeValue: value, parentElement: parent});
  const p = element("P"), span = element("EM"), ruby = element("RT", true);
  const nodes = [p, text("under", p), span, text("water", span), p, text("words", p), ruby, text("ignored", ruby)];
  const doc = {body: {}, createTreeWalker: () => {let i = 0; return { nextNode: () => nodes[i++] };}};
  assert.equal(chapterText(doc), "\nunderwater\nwords");
  assert.equal(countChapterUnits(chapterText(doc)), 2);
});

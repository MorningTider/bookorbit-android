const cjk = /[\p{Script=Han}\p{Script=Hiragana}\p{Script=Katakana}\p{Script=Hangul}]/gu;
const words = /[\p{L}\p{N}]+(?:[’'][\p{L}\p{N}]+)*/gu;
const excluded = 'script,style,noscript,rt,rp,[hidden],[aria-hidden="true"],[data-reader-ui]';
const blocks = /^(?:ADDRESS|ARTICLE|ASIDE|BLOCKQUOTE|BR|DD|DIV|DL|DT|FIGCAPTION|FIGURE|FOOTER|H[1-6]|HEADER|HR|LI|MAIN|NAV|OL|P|PRE|SECTION|TABLE|TD|TH|TR|UL)$/;

export function countChapterUnits(text) {
  if (typeof text !== "string" || !text) return 0;
  let characters = 0;
  for (const _ of text.matchAll(cjk)) characters++;
  const remaining = text.replace(cjk, " ");
  let count = characters;
  for (const _ of remaining.matchAll(words)) count++;
  return count;
}

export function chapterText(doc) {
  const root = doc?.body;
  if (!root) return null;
  const walker = doc.createTreeWalker(root, 5);
  const parts = [];
  for (let node = walker.nextNode(); node; node = walker.nextNode()) {
    const element = node.nodeType === 1 ? node : node.parentElement;
    if (element?.closest(excluded)) continue;
    if (node.nodeType === 3) parts.push(node.nodeValue ?? "");
    else if (blocks.test(node.tagName)) parts.push("\n");
  }
  return parts.join("");
}

// Only rendered chapter documents are counted. Weak keys release counts when the renderer unloads them.
export function createChapterCounter(readText = chapterText) {
  const counts = new WeakMap();
  return (doc) => {
    if (!doc?.body) return null;
    if (counts.has(doc)) return counts.get(doc);
    const text = readText(doc);
    if (text == null) return null;
    const count = countChapterUnits(text);
    counts.set(doc, count);
    return count;
  };
}

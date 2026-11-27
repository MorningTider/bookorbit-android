export function createReadAlong(getView, post) {
  let available = false;
  let playing = false;
  let started = false;
  let rate = 1;
  let overlay = null;
  let lastElement = null;
  const emit = () => post({ type: "readAlong", available, playing, rate });
  function highlight(event) {
    const view = getView();
    const target = view.resolveNavigation(event.detail.text);
    Promise.resolve(view.renderer.goTo(target)).then(() => {
      const doc = view.renderer.getContents().find(item => item.index === target.index)?.doc;
      if (!doc) return;
      if (!doc.getElementById("bo-readalong-style")) {
        const style = doc.createElement("style");
        style.id = "bo-readalong-style";
        style.textContent = ".bo-readalong-active{background:rgba(250,204,21,.45)!important;border-radius:.15em;}";
        doc.head.appendChild(style);
      }
      lastElement?.classList.remove("bo-readalong-active");
      lastElement = target.anchor(doc);
      lastElement?.classList.add("bo-readalong-active");
    }).catch(error => { playing = false; emit(); post({type:"error", message:String(error.message || error)}); });
  }
  function unhighlight() { lastElement?.classList.remove("bo-readalong-active"); lastElement = null; }
  function ended() { playing = false; started = false; unhighlight(); emit(); }
  function detach() {
    overlay?.stop();
    overlay?.removeEventListener("highlight", highlight);
    overlay?.removeEventListener("unhighlight", unhighlight);
    overlay?.removeEventListener("end", ended);
    overlay?.removeEventListener("error", ended);
    overlay = null; started = false; playing = false; available = false;
  }
  function attach() {
    detach(); overlay = getView()?.mediaOverlay;
    available = !!overlay;
    overlay?.addEventListener("highlight", highlight);
    overlay?.addEventListener("unhighlight", unhighlight);
    overlay?.addEventListener("end", ended);
    overlay?.addEventListener("error", ended);
    emit();
  }
  async function command(cmd) {
    if (!available) return;
    if (cmd.action === "rate") { rate = Math.max(.5, Math.min(4, Number(cmd.rate) || 1)); overlay.setRate(rate); }
    else if (cmd.action === "pause") { overlay.pause(); playing = false; }
    else if (cmd.action === "stop") { overlay.stop(); started = false; playing = false; }
    else if (cmd.action === "next") overlay.next();
    else if (cmd.action === "previous") overlay.prev();
    else if (cmd.action === "toggle") {
      if (playing) { overlay.pause(); playing = false; }
      else {
        overlay.setRate(rate);
        if (started) overlay.resume();
        else { await getView().startMediaOverlay(); started = true; }
        playing = true;
      }
    }
    emit();
  }
  return { attach, detach, command };
}

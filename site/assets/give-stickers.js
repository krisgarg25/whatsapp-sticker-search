// "Send" on the free stickers: hands the 512 x 512 WebP to the phone's share menu, which WhatsApp takes as a sticker.
// Where a browser can't share files, or on iPhone (WhatsApp there makes stickers from saved pictures), only Save shows.
(() => {
  const probe = () => { try { return navigator.canShare({ files: [new File([new Uint8Array(1)], "a.webp", { type: "image/webp" })] }); } catch { return false; } };
  const phone = /Android/i.test(navigator.userAgent);
  if (!phone || !probe()) return;
  const failed = document.currentScript ? document.currentScript.dataset.failed : "";
  const files = new Map();
  const load = (url) => {
    if (!files.has(url)) {
      files.set(url, fetch(url).then((r) => { if (!r.ok) throw new Error(r.status); return r.blob(); })
        .then((b) => new File([b], url.split("/").pop(), { type: "image/webp" }))
        .catch((e) => { files.delete(url); throw e; }));
    }
    return files.get(url);
  };
  for (const b of document.querySelectorAll(".btn--send")) {
    const save = b.nextElementSibling;
    b.hidden = false;
    b.addEventListener("pointerdown", () => load(save.href).catch(() => {}));
    b.addEventListener("click", async () => {
      try { await navigator.share({ files: [await load(save.href)] }); }
      catch (e) {
        if (e.name === "AbortError") return; // closed the share menu
        b.textContent = failed; b.disabled = true;
      }
    });
  }
})();

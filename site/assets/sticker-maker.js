// The online sticker maker: a photo becomes a 512 x 512 WebP under 100 KB, drawn on this device. Nothing is uploaded.
(() => {
  const form = document.getElementById("maker"), canvas = document.getElementById("stage"), g = canvas.getContext("2d");
  const $ = (id) => document.getElementById(id), W = JSON.parse(form.dataset.words);
  const S = 512, PAD = 10, EDGE = 14, LIMIT = 100000;
  const send = $("send"), save = $("save"), status = $("made");
  let img = null, mine = false, zoom = 1, dx = 0, dy = 0, file = null, job = 0, timer = 0;
  const pick = (name) => form.elements[name].value;

  const layer = () => { const c = document.createElement("canvas"); c.width = c.height = S; return c; };
  function shapePath(c, inset) {
    c.beginPath();
    if (pick("shape") === "circle") c.arc(S / 2, S / 2, S / 2 - inset, 0, Math.PI * 2);
    else c.roundRect(inset, inset, S - inset * 2, S - inset * 2, 84 - inset / 2);
  }
  // Where the picture goes: filling the frame, or all of it inside the frame for "Whole picture".
  function place(full, inset) {
    const box = S - inset * 2, k = (full ? Math.min : Math.max)(box / img.width, box / img.height) * zoom;
    const w = img.width * k, h = img.height * k;
    const mx = Math.max(0, (w - box) / 2) + (full ? box / 3 : 0), my = Math.max(0, (h - box) / 2) + (full ? box / 3 : 0);
    dx = Math.min(mx, Math.max(-mx, dx)); dy = Math.min(my, Math.max(-my, dy));
    return [S / 2 - w / 2 + dx, S / 2 - h / 2 + dy, w, h];
  }
  // A white edge that follows whatever is drawn: the picture's outline, stamped around itself.
  function whiteEdge(src, r) {
    const flat = layer(), f = flat.getContext("2d");
    f.drawImage(src, 0, 0); f.globalCompositeOperation = "source-in"; f.fillStyle = "#fff"; f.fillRect(0, 0, S, S);
    const out = layer(), o = out.getContext("2d");
    for (let i = 0; i < 40; i++) { const a = (Math.PI * i) / 20; o.drawImage(flat, Math.cos(a) * r, Math.sin(a) * r); }
    return out;
  }
  function words(c) {
    const t = $("words").value.trim();
    if (!t) return;
    let size = 92;
    const font = () => { c.font = `800 ${size}px "Bricolage Grotesque", "Noto Sans Devanagari", "Noto Sans Arabic", system-ui, sans-serif`; };
    for (font(); size > 26 && c.measureText(t).width > S - 84; size -= 2) font();
    const y = pick("place") === "top" ? PAD + EDGE + size * 0.62 : S - PAD - EDGE - size * 0.52;
    c.textAlign = "center"; c.textBaseline = "middle"; c.lineJoin = "round";
    c.strokeStyle = "#fff"; c.lineWidth = size * 0.2 + 22; if ($("edge").checked) c.strokeText(t, S / 2, y);
    c.strokeStyle = "#231C2E"; c.lineWidth = size * 0.2; c.strokeText(t, S / 2, y);
    c.fillStyle = pick("color"); c.fillText(t, S / 2, y);
  }
  function draw() {
    g.clearRect(0, 0, S, S);
    if (!img) return;
    const edge = $("edge").checked, full = pick("shape") === "full";
    if (full) {
      const art = layer(), a = art.getContext("2d");
      a.save(); a.beginPath(); a.rect(PAD + EDGE, PAD + EDGE, S - 2 * (PAD + EDGE), S - 2 * (PAD + EDGE)); a.clip();
      a.drawImage(img, ...place(true, PAD + EDGE)); a.restore();
      if (edge) g.drawImage(whiteEdge(art, EDGE), 0, 0);
      g.drawImage(art, 0, 0);
    } else {
      if (edge) { g.fillStyle = "#fff"; shapePath(g, PAD); g.fill(); }
      const inset = PAD + (edge ? EDGE : 0);
      g.save(); shapePath(g, inset); g.clip(); g.drawImage(img, ...place(false, inset)); g.restore();
    }
    words(g);
  }

  // The note WhatsApp reads a sticker's pack name from: JSON in the file's EXIF block (tag 0x5741).
  async function label(blob, pack) {
    const d = new Uint8Array(await blob.arrayBuffer()), v = new DataView(d.buffer), parts = [];
    let alpha = false;
    for (let at = 12; at + 8 <= d.length;) {
      const id = String.fromCharCode(...d.subarray(at, at + 4)), n = v.getUint32(at + 4, true);
      if (id === "ALPH" || id === "VP8L") alpha = true;
      if (id !== "VP8X" && id !== "EXIF" && id !== "ICCP") parts.push([id, d.subarray(at + 8, at + 8 + n)]);
      at += 8 + n + (n & 1);
    }
    const x = new Uint8Array(10); x[0] = (alpha ? 0x10 : 0) | 0x08;
    x.set([255, 1, 0, 255, 1, 0], 4); // 512 - 1, twice, 24-bit little-endian
    const note = new TextEncoder().encode(JSON.stringify({ "sticker-pack-id": "app.stickerfind.maker", "sticker-pack-name": pack, "sticker-pack-publisher": "", emojis: ["😀"] }));
    const exif = new Uint8Array(22 + note.length);
    exif.set([0x49, 0x49, 0x2a, 0, 8, 0, 0, 0, 1, 0, 0x41, 0x57, 7, 0]); new DataView(exif.buffer).setUint32(14, note.length, true); exif[18] = 0x16; exif.set(note, 22);
    const all = [["VP8X", x], ...parts, ["EXIF", exif]], size = all.reduce((s, [, b]) => s + 8 + b.length + (b.length & 1), 12);
    const out = new Uint8Array(size), o = new DataView(out.buffer), put = (t, at) => { for (let i = 0; i < 4; i++) out[at + i] = t.charCodeAt(i); };
    put("RIFF", 0); o.setUint32(4, size - 8, true); put("WEBP", 8);
    let at = 12;
    for (const [t, b] of all) { put(t, at); o.setUint32(at + 4, b.length, true); out.set(b, at + 8); at += 8 + b.length + (b.length & 1); }
    return new Blob([out], { type: "image/webp" });
  }
  const encode = (type, q) => new Promise((ok) => canvas.toBlob(ok, type, q));
  async function make() {
    const me = ++job;
    file = null; send.disabled = save.disabled = true; status.textContent = W.making;
    let blob = await encode("image/webp", 0.92);
    if (me !== job) return;
    const name = ($("words").value.trim().toLowerCase().replace(/[^\p{L}\p{M}\p{N}]+/gu, "-").replace(/^-|-$/g, "") || W.file) + "-" + W.file;
    if (!blob || blob.type !== "image/webp") { // Safari
      blob = await encode("image/png");
      if (me !== job || !blob) return;
      file = new File([blob], name + ".png", { type: "image/png" });
      save.disabled = false; send.hidden = true; status.textContent = W.nowebp;
      return;
    }
    for (let q = 0.84; blob.size > LIMIT - 400 && q > 0.2; q -= 0.12) { blob = await encode("image/webp", q); if (me !== job) return; }
    if (blob.size > LIMIT - 400) { status.textContent = W.big; return; }
    blob = await label(blob, $("pack").value.trim());
    if (me !== job) return;
    file = new File([blob], name + ".webp", { type: "image/webp" });
    save.disabled = false;
    if (/Android/i.test(navigator.userAgent) && navigator.canShare && navigator.canShare({ files: [file] })) { send.hidden = false; send.disabled = false; }
    status.textContent = W.ready.replace("{kb}", Math.max(1, Math.round(blob.size / 1024)));
  }
  function change() { draw(); if (!mine) return; clearTimeout(timer); send.disabled = save.disabled = true; timer = setTimeout(make, 250); }

  function use(blob) {
    if (!blob) return;
    const url = URL.createObjectURL(blob), pic = new Image();
    pic.onload = () => {
      // Big camera photos are brought down to a size that is quick to redraw.
      const k = Math.min(1, 2048 / Math.max(pic.naturalWidth, pic.naturalHeight)), c = document.createElement("canvas");
      c.width = Math.max(1, Math.round((pic.naturalWidth || S) * k)); c.height = Math.max(1, Math.round((pic.naturalHeight || S) * k));
      const x = c.getContext("2d"); x.imageSmoothingQuality = "high"; x.drawImage(pic, 0, 0, c.width, c.height);
      URL.revokeObjectURL(url);
      img = c; mine = true; zoom = 1; dx = dy = 0; $("zoom").value = 1;
      const t = form.querySelector("[data-change]"); t.textContent = t.dataset.change;
      form.classList.add("has-photo"); change();
    };
    pic.onerror = () => { URL.revokeObjectURL(url); status.textContent = W.bad; };
    pic.src = url;
  }
  $("photo").addEventListener("change", (e) => { use(e.target.files[0]); e.target.value = ""; });
  form.addEventListener("dragover", (e) => { e.preventDefault(); form.classList.add("drop"); });
  form.addEventListener("dragleave", () => form.classList.remove("drop"));
  form.addEventListener("drop", (e) => { e.preventDefault(); form.classList.remove("drop"); use(e.dataTransfer.files[0]); });
  addEventListener("paste", (e) => { const f = [...e.clipboardData.files].find((x) => x.type.startsWith("image/")); if (f) use(f); });
  form.addEventListener("submit", (e) => e.preventDefault());
  form.addEventListener("input", (e) => { if (e.target.id === "photo") return; if (e.target.id === "zoom") zoom = +e.target.value; change(); });

  // Drag with one finger or the mouse, pinch with two.
  const on = new Map(); let gap = 0;
  const toCanvas = () => S / canvas.getBoundingClientRect().width;
  const spread = () => { const [a, b] = [...on.values()]; return Math.hypot(a.x - b.x, a.y - b.y); };
  canvas.addEventListener("pointerdown", (e) => { if (!mine) return; canvas.setPointerCapture(e.pointerId); on.set(e.pointerId, { x: e.clientX, y: e.clientY }); if (on.size === 2) gap = spread(); });
  canvas.addEventListener("pointermove", (e) => {
    const p = on.get(e.pointerId); if (!p) return;
    if (on.size === 1) { dx += (e.clientX - p.x) * toCanvas(); dy += (e.clientY - p.y) * toCanvas(); }
    on.set(e.pointerId, { x: e.clientX, y: e.clientY });
    if (on.size === 2) { const now = spread(); zoom = Math.min(4, Math.max(1, zoom * now / (gap || now))); gap = now; $("zoom").value = zoom; }
    change();
  });
  for (const t of ["pointerup", "pointercancel"]) canvas.addEventListener(t, (e) => on.delete(e.pointerId));
  canvas.addEventListener("wheel", (e) => { if (!mine) return; e.preventDefault(); zoom = Math.min(4, Math.max(1, zoom * (e.deltaY < 0 ? 1.06 : 0.94))); $("zoom").value = zoom; change(); }, { passive: false });

  send.addEventListener("click", async () => { try { await navigator.share({ files: [file] }); } catch (e) { if (e.name !== "AbortError") status.textContent = W.failed; } });
  save.addEventListener("click", () => {
    const a = document.createElement("a"); a.href = URL.createObjectURL(file); a.download = file.name; a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 4000);
  });
  // Until a photo is chosen, the frame shows a sample so the settings make sense.
  const sample = new Image(); sample.onload = () => { if (!mine) { img = sample; draw(); } }; sample.src = form.dataset.sample;
  document.fonts.load('800 40px "Bricolage Grotesque"').then(draw).catch(() => {});
})();

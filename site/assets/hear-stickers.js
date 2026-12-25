// Sound stickers that play when tapped, one at a time; a second tap stops the sound.
(() => {
  let audio = null, playing = null;
  const stop = () => { if (audio) audio.pause(); if (playing) { playing.classList.remove("is-on"); playing.removeAttribute("aria-pressed"); } audio = playing = null; };
  for (const b of document.querySelectorAll(".hear")) {
    b.addEventListener("click", () => {
      const same = playing === b;
      stop();
      if (same) return;
      audio = new Audio(b.dataset.sound);
      playing = b;
      b.classList.add("is-on");
      b.setAttribute("aria-pressed", "true");
      const mine = audio;
      const done = () => { if (audio === mine) stop(); };
      audio.addEventListener("ended", done);
      audio.addEventListener("error", done);
      audio.play().catch(done);
    });
  }
})();

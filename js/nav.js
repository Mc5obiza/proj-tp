const slides = [...document.querySelectorAll(".slide")];
const counter = document.querySelector(".counter"), progress = document.querySelector(".progress-track"), fill = document.querySelector(".progress-fill");
let current = 0, touchStart = 0;
function go(index) {
  current = (index + slides.length) % slides.length;
  slides.forEach((slide, i) => { slide.classList.toggle("active", i === current); slide.setAttribute("aria-hidden", !document.body.classList.contains("overview") && i !== current); });
  counter.innerHTML = `${String(current + 1).padStart(2, "0")} <i>/</i> ${String(slides.length).padStart(2, "0")}`;
  progress.setAttribute("aria-valuenow", current + 1); fill.style.width = `${(current + 1) / slides.length * 100}%`;
  if (location.hash !== `#${current + 1}`) history.replaceState(null, "", `#${current + 1}`);
}
function overview() {
  const open = document.body.classList.toggle("overview");
  slides.forEach((slide, i) => slide.setAttribute("aria-hidden", !open && i !== current));
}
document.querySelector(".previous").addEventListener("click", () => go(current - 1));
document.querySelector(".next").addEventListener("click", () => go(current + 1));
document.querySelector(".overview-button").addEventListener("click", overview);
document.querySelector(".fullscreen-button").addEventListener("click", () => document.fullscreenElement ? document.exitFullscreen() : document.documentElement.requestFullscreen());
slides.forEach((slide, i) => slide.addEventListener("click", () => { if (document.body.classList.contains("overview")) { go(i); overview(); } }));
document.addEventListener("keydown", event => {
  if (["ArrowRight", " ", "PageDown"].includes(event.key)) { event.preventDefault(); go(current + 1); }
  if (["ArrowLeft", "PageUp"].includes(event.key)) { event.preventDefault(); go(current - 1); }
  if (event.key.toLowerCase() === "f") document.querySelector(".fullscreen-button").click();
  if (event.key.toLowerCase() === "o") overview();
  if (event.key === "Escape" && document.body.classList.contains("overview")) { document.body.classList.remove("overview"); slides.forEach((slide, i) => slide.setAttribute("aria-hidden", i !== current)); }
});
window.addEventListener("hashchange", () => { const target = Number(location.hash.slice(1)); if (target > 0 && target <= slides.length) go(target - 1); });
document.addEventListener("touchstart", event => { touchStart = event.changedTouches[0].clientX; }, { passive: true });
document.addEventListener("touchend", event => { const delta = event.changedTouches[0].clientX - touchStart; if (Math.abs(delta) > 60) go(current + (delta < 0 ? 1 : -1)); }, { passive: true });
const initialSlide = Number(location.hash.slice(1)); go(initialSlide > 0 && initialSlide <= slides.length ? initialSlide - 1 : 0);

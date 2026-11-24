const $ = id => document.getElementById(id);
const drawer = $("drawer");

// Spring Security CSRF for every htmx request
document.body.addEventListener("htmx:configRequest", e => {
  const t = document.querySelector('meta[name="_csrf"]');
  if (t) e.detail.headers["X-CSRF-TOKEN"] = t.content;
});

// optimistic add: show the line instantly, the server response replaces it
function optimistic(b) {
  const cart = $("cart");
  b._snap = { html: cart.innerHTML, count: $("count").textContent };
  if (!cart.querySelector("ul")) cart.innerHTML = "<h3>YOUR CART</h3><ul></ul>";
  cart.querySelector(".empty")?.remove();
  const ul = cart.querySelector("ul");
  let li = ul.querySelector('li[data-id="' + b.dataset.id + '"]');
  if (!li) {
    li = document.createElement("li");
    li.dataset.id = b.dataset.id; li.dataset.qty = 0; li.dataset.unit = b.dataset.price;
    li.innerHTML = '<span class="t"></span><span class="p"></span>';
    ul.append(li);
  }
  const q = ++li.dataset.qty;
  li.querySelector(".t").textContent = q + " × " + b.dataset.name;
  li.querySelector(".p").textContent = Math.round(q * li.dataset.unit).toString().replace(/\B(?=(\d{3})+(?!\d))/g, " ") + " Ar";
  $("count").textContent = +$("count").textContent + 1;
  drawer.classList.add("open");
}

document.addEventListener("click", e => {
  const t = e.target;
  if (!t.isConnected) return;
  if (t.closest("[data-cart]")) { drawer.classList.toggle("open"); return; }
  const b = t.closest("[data-price]");
  if (b) { optimistic(b); return; }
  if (t.closest("[data-close]") || !drawer.contains(t)) drawer.classList.remove("open");
});

// backend failed: roll the optimistic line back
["htmx:responseError", "htmx:sendError"].forEach(n => document.body.addEventListener(n, e => {
  const s = e.target._snap;
  if (s) { $("cart").innerHTML = s.html; $("count").textContent = s.count; }
}));

// close the drawer shortly after "Thank you"
document.body.addEventListener("htmx:afterSwap", e => {
  if (e.target.querySelector("#thanks")) setTimeout(() => drawer.classList.remove("open"), 2500);
});

// product gallery: arrows, thumbnails, click-to-enlarge lightbox
const gallery = document.querySelector("[data-gallery]");
if (gallery) {
  const main = gallery.querySelector("[data-main]");
  const thumbs = [...gallery.querySelectorAll(".thumb")];
  const urls = thumbs.length ? thumbs.map(t => t.dataset.full) : [main.getAttribute("src")];
  let idx = 0;
  const lb = document.createElement("div");
  lb.id = "lb";
  lb.innerHTML = '<button class="x" aria-label="Close">✕</button><img alt=""><button class="p" aria-label="Previous photo">‹</button><button class="n" aria-label="Next photo">›</button>';
  document.body.append(lb);
  const lbImg = lb.querySelector("img");
  if (urls.length < 2) lb.querySelectorAll(".p,.n").forEach(b => b.remove());

  const show = i => {
    idx = (i + urls.length) % urls.length;
    main.src = urls[idx];
    lbImg.src = urls[idx];
    thumbs.forEach((t, n) => t.classList.toggle("on", n === idx));
  };
  const closeLb = () => lb.classList.remove("open");

  gallery.addEventListener("click", e => {
    const nav = e.target.closest("[data-nav]"), th = e.target.closest(".thumb");
    if (nav) show(idx + +nav.dataset.nav);
    else if (th) show(thumbs.indexOf(th));
    else if (e.target === main) { lbImg.src = urls[idx]; lb.classList.add("open"); }
  });
  lb.addEventListener("click", e => {
    if (e.target.closest(".p")) show(idx - 1);
    else if (e.target.closest(".n")) show(idx + 1);
    else closeLb(); // backdrop, image or ✕
  });
  document.addEventListener("keydown", e => {
    if (!lb.classList.contains("open")) return;
    if (e.key === "Escape") closeLb();
    else if (e.key === "ArrowLeft") show(idx - 1);
    else if (e.key === "ArrowRight") show(idx + 1);
  });
}

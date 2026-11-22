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
  li.querySelector(".p").textContent = "$" + (q * li.dataset.unit).toFixed(2);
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

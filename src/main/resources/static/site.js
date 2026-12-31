document.documentElement.classList.add("js");
const $ = id => document.getElementById(id);
const drawer = $("drawer");
const cartButton = document.querySelector("[data-cart]");
const FOCUSABLE = 'a[href],button:not([disabled]),input:not([disabled]),select,textarea,[tabindex]:not([tabindex="-1"])';

// keep Tab inside an open dialog
function trapTab(e, dialog) {
  if (e.key !== "Tab") return;
  const items = [...dialog.querySelectorAll(FOCUSABLE)];
  if (!items.length) return;
  const first = items[0], last = items[items.length - 1];
  if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last.focus(); }
  else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first.focus(); }
}

const drawerOpen = () => drawer.classList.contains("open");
function openDrawer() {
  if (drawerOpen()) return;
  drawer.inert = false;
  drawer.classList.add("open");
  drawer.querySelector("[data-close]").focus();
}
function closeDrawer() {
  if (!drawerOpen()) return;
  const hadFocus = drawer.contains(document.activeElement);
  drawer.classList.remove("open");
  drawer.inert = true;
  if (hadFocus) cartButton.focus();
}

// a destructive form asks first
document.addEventListener("submit", e => {
  const message = e.target.dataset?.confirm;
  if (message && !confirm(message)) e.preventDefault();
});

// the nav marks the current filter when htmx swaps the grid
document.addEventListener("click", e => {
  const link = e.target.closest?.("header nav a[hx-get]");
  if (!link) return;
  document.querySelectorAll("header nav a").forEach(a => a.removeAttribute("aria-current"));
  link.setAttribute("aria-current", "page");
});

// Spring Security CSRF for every htmx request
document.body.addEventListener("htmx:configRequest", e => {
  const t = document.querySelector('meta[name="_csrf"]');
  if (t) e.detail.headers["X-CSRF-TOKEN"] = t.content;
});

// optimistic add: show the line instantly, the server response replaces it
function optimistic(b) {
  const cart = $("cart");
  b._snap = { html: cart.innerHTML, count: $("count").textContent };
  if (!cart.querySelector("ul")) cart.innerHTML = "<h2>YOUR CART</h2><ul></ul>";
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
  openDrawer();
}

document.addEventListener("click", e => {
  const t = e.target;
  if (!t.isConnected) return;
  if (t.closest("[data-cart]")) { if (drawerOpen()) closeDrawer(); else openDrawer(); return; }
  const b = t.closest("[data-price]");
  if (b) { optimistic(b); return; }
  if (t.closest("[data-close]") || !drawer.contains(t)) closeDrawer();
});

document.addEventListener("keydown", e => {
  if (!drawerOpen() || $("lb")?.classList.contains("open")) return;
  if (e.key === "Escape") closeDrawer();
  else trapTab(e, drawer);
});

// backend failed: roll the optimistic line back
["htmx:responseError", "htmx:sendError"].forEach(n => document.body.addEventListener(n, e => {
  const s = e.target._snap;
  if (s) { $("cart").innerHTML = s.html; $("count").textContent = s.count; }
}));

// a failed request says so: an alert with the fix, never an empty target
function showRequestError(status) {
  let toast = $("toast");
  if (!toast) { toast = document.createElement("div"); toast.id = "toast"; toast.className = "toast"; document.body.append(toast); }
  const message = document.createElement("p");
  message.className = "err";
  message.setAttribute("role", "alert");
  message.textContent = status === 401 ? "Your session expired. Reload the page." : status === 403 ? "You cannot do that, or your session expired. Reload the page." : "Something went wrong. Try again.";
  const dismiss = document.createElement("button");
  dismiss.type = "button"; dismiss.className = "link"; dismiss.textContent = "DISMISS";
  dismiss.addEventListener("click", () => toast.remove());
  toast.replaceChildren(message, dismiss);
}
document.body.addEventListener("htmx:responseError", e => showRequestError(e.detail.xhr.status));
document.body.addEventListener("htmx:sendError", () => showRequestError(0));

// close the drawer shortly after "Thank you"
document.body.addEventListener("htmx:afterSwap", e => {
  if (e.target.querySelector("#thanks")) setTimeout(closeDrawer, 2500);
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
  lb.setAttribute("role", "dialog");
  lb.setAttribute("aria-modal", "true");
  lb.setAttribute("aria-label", "Photo viewer");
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
  let opener = null;
  const openLb = () => { opener = document.activeElement; lbImg.src = urls[idx]; lb.classList.add("open"); lb.querySelector(".x").focus(); };
  const closeLb = () => { lb.classList.remove("open"); opener?.focus(); };

  gallery.addEventListener("click", e => {
    const nav = e.target.closest("[data-nav]"), th = e.target.closest(".thumb");
    if (nav) show(idx + +nav.dataset.nav);
    else if (th) show(thumbs.indexOf(th));
    else if (e.target.closest("[data-enlarge]")) openLb();
  });
  lb.addEventListener("click", e => {
    if (e.target.closest(".p")) show(idx - 1);
    else if (e.target.closest(".n")) show(idx + 1);
    else closeLb(); // backdrop, image or ✕
  });
  document.addEventListener("keydown", e => {
    if (!lb.classList.contains("open")) return;
    if (e.key === "Escape") closeLb();
    else if (e.key === "Tab") trapTab(e, lb);
    else if (e.key === "ArrowLeft") show(idx - 1);
    else if (e.key === "ArrowRight") show(idx + 1);
  });
}

// user page search: filter the cards already shown at once; the htmx request then swaps in the server result.
// The field and the grid are looked up on each event because a tab switch replaces the search form.
const noun = () => $("result-count")?.dataset.noun || "product";
const plural = n => n + " " + noun() + (n === 1 ? "" : "s");
function filterCards() {
  const searchInput = $("q"), searchGrid = $("grid");
  if (!searchInput || !searchGrid) return;
  const term = searchInput.value.trim().toLowerCase();
  const cards = [...searchGrid.querySelectorAll(".card[data-search]")];
  if (!cards.length) return;
  let shown = 0;
  cards.forEach(c => {
    c.hidden = !c.dataset.search.includes(term);
    if (!c.hidden) shown++;
    else { const box = c.querySelector(".pick input"); if (box) box.checked = false; }
  });
  syncSelection();
  const count = $("result-count");
  // a paged list shows its server total again once the field is empty; the pager waits for the server result while filtering
  if (count) count.textContent = plural(term || !count.dataset.total ? shown : +count.dataset.total);
  searchGrid.querySelector(".pager")?.toggleAttribute("hidden", term !== "");
  searchGrid.querySelector("[data-no-match]")?.remove();
  if (shown) return;
  const note = document.createElement("p");
  note.className = "muted";
  note.dataset.noMatch = "";
  note.append("No " + noun() + ' matches "' + searchInput.value.trim() + '". ');
  const clear = document.createElement("a");
  const path = searchInput.getAttribute("hx-get");
  clear.href = path; clear.textContent = "Clear search";
  clear.setAttribute("hx-get", path); clear.setAttribute("hx-target", "#grid"); clear.setAttribute("hx-push-url", "true");
  clear.dataset.clear = "";
  note.append(clear);
  searchGrid.prepend(note);
  htmx.process(note);
}
document.addEventListener("input", e => { if (e.target.id === "q") filterCards(); });
document.addEventListener("click", e => {
  const input = $("q");
  if (input && e.target.closest?.("[data-clear]")) { input.value = ""; input.focus(); }
});

// select mode on the Products tab: checkboxes on the cards and a toolbar that acts on the checked products only
const checkedBoxes = () => [...document.querySelectorAll("#grid .pick input:checked")];
function syncSelection() {
  const bulk = $("bulk");
  if (!bulk) return;
  const count = checkedBoxes().length;
  bulk.querySelector("[data-selected-count]").textContent = count;
  bulk.querySelectorAll("[name=action]").forEach(b => { b.disabled = count === 0; });
}
function setSelectMode(on) {
  if (on) document.body.dataset.select = "on"; else delete document.body.dataset.select;
  document.querySelector("[data-select-toggle]")?.setAttribute("aria-pressed", on);
  const bulk = $("bulk");
  if (bulk) bulk.hidden = !on;
  if (!on) document.querySelectorAll("#grid .pick input").forEach(b => { b.checked = false; });
  syncSelection();
}
let keptSelection = new Set();
document.addEventListener("click", e => {
  if (e.target.closest("[data-select-toggle]")) setSelectMode(document.body.dataset.select !== "on");
  else if (e.target.closest("[data-select-all]")) {
    document.querySelectorAll("#grid .card:not([hidden]) .pick input").forEach(b => { b.checked = true; });
    syncSelection();
  } else if (e.target.closest("#bulk .menu-list button")) e.target.closest("details").open = false;
});
document.addEventListener("click", e => {
  const del = e.target.closest("#bulk [name=action][value=delete]");
  if (!del) return;
  const count = checkedBoxes().length;
  if (!confirm("Delete " + count + (count === 1 ? " product" : " products") + "? This cannot be undone.")) { e.preventDefault(); e.stopPropagation(); }
}, true);
document.addEventListener("change", e => { if (e.target.closest?.(".pick")) syncSelection(); });
// a search or an action swaps the grid: the mode stays on and the checked products that are still shown stay checked
document.body.addEventListener("htmx:beforeSwap", e => {
  if (e.detail.target?.id !== "grid") return;
  keptSelection = e.detail.requestConfig?.elt?.id === "bulk" ? new Set() : new Set(checkedBoxes().map(b => b.value));
});
document.body.addEventListener("htmx:afterSwap", e => {
  if (e.target.id !== "grid") return;
  document.querySelectorAll("#grid .pick input").forEach(b => { b.checked = keptSelection.has(b.value); });
  syncSelection();
});
document.addEventListener("keydown", e => {
  const open = document.querySelector("details.menu[open]");
  if (e.key === "Escape" && open) { open.open = false; open.querySelector("summary").focus(); }
});

// user page tabs: htmx swaps the panel and the search form; the tab links keep the focus and only their marker moves
document.body.addEventListener("htmx:afterSwap", e => {
  if (e.target.id !== "panel") return;
  setSelectMode(false);
  const tab = e.target.querySelector("[data-panel-tab]")?.dataset.panelTab;
  document.querySelectorAll(".tabs a[data-tab]").forEach(a => {
    if (a.dataset.tab === tab) a.setAttribute("aria-current", "page");
    else a.removeAttribute("aria-current");
  });
});

// article editor: EDIT, LIVE and READING modes (the preview is fetched by htmx, so everything here needs JavaScript only), toolbar, scroll sync
const editorBox = document.querySelector("[data-editor]");
if (editorBox) {
  const MODES = ["edit", "live", "reading"];
  const body = $("body"), preview = $("preview");
  const modeButtons = [...editorBox.querySelectorAll("[data-mode-button]")];
  const setMode = mode => {
    editorBox.dataset.mode = mode;
    modeButtons.forEach(b => b.setAttribute("aria-pressed", b.dataset.modeButton === mode));
    try { localStorage.setItem("editor-mode", mode); } catch (_) { /* private mode: the mode is not remembered */ }
  };
  let savedMode = null;
  try { savedMode = localStorage.getItem("editor-mode"); } catch (_) { /* private mode */ }
  setMode(MODES.includes(savedMode) ? savedMode : "live");
  modeButtons.forEach(b => b.addEventListener("click", () => setMode(b.dataset.modeButton)));
  document.addEventListener("keydown", e => {
    if (!(e.ctrlKey || e.metaKey) || e.key.toLowerCase() !== "e" || !editorBox.closest("form").contains(e.target)) return;
    e.preventDefault();
    setMode(MODES[(MODES.indexOf(editorBox.dataset.mode) + 1) % MODES.length]);
  });
  const followEditor = () => {
    const ratio = body.scrollTop / Math.max(1, body.scrollHeight - body.clientHeight);
    preview.scrollTop = ratio * (preview.scrollHeight - preview.clientHeight);
  };
  body.addEventListener("scroll", followEditor);
  preview.addEventListener("htmx:afterSwap", followEditor);
  editorBox.querySelectorAll("[data-wrap]").forEach(b => b.addEventListener("click", () => {
    const [before, after] = b.dataset.wrap.split("|");
    const { selectionStart: start, selectionEnd: end, value } = body;
    if (after === undefined) {
      const lineStart = value.lastIndexOf("\n", start - 1) + 1;
      body.setRangeText(before, lineStart, lineStart, "preserve");
    } else {
      body.setRangeText(before + value.slice(start, end) + after, start, end, "end");
    }
    body.focus();
    body.dispatchEvent(new Event("input", { bubbles: true }));
  }));
}
const editor = document.querySelector("form[data-unsaved]");
if (editor) {
  let dirty = false;
  editor.addEventListener("input", () => { dirty = true; });
  editor.addEventListener("submit", () => { dirty = false; });
  window.addEventListener("beforeunload", e => { if (dirty) { e.preventDefault(); e.returnValue = ""; } });
}

// product picker (admin hero product): a native dialog with a search; choosing fills the hidden field and its visible name
document.addEventListener("click", e => {
  const opener = e.target.closest("[data-pick-open]");
  if (opener) {
    const dialog = $(opener.dataset.pickOpen);
    dialog.showModal();
    dialog.querySelector("input[type=search], input:not([type=hidden])")?.focus();
    return;
  }
  const dialog = e.target.closest("dialog.picker");
  if (!dialog) return;
  const choice = e.target.closest("[data-pick]");
  if (!choice && !e.target.closest("[data-pick-close]")) return;
  if (choice) {
    $(dialog.dataset.input).value = choice.dataset.pick;
    $(dialog.dataset.label).textContent = choice.dataset.pickName;
  }
  dialog.close();
});
document.querySelectorAll("dialog.picker").forEach(dialog => dialog.addEventListener("close", () => $(dialog.dataset.opener)?.focus()));

// a form with data-draft keeps its fields in localStorage across reloads until it is submitted; files cannot be kept
document.querySelectorAll("form[data-draft]").forEach(form => {
  const key = "draft:" + form.dataset.draft;
  const kept = form.elements;
  const keepable = field => field.name && !["file", "hidden", "submit", "button"].includes(field.type);
  const valueOf = field => field.type === "checkbox" ? field.checked : field.value;
  let saved = {};
  try { saved = JSON.parse(localStorage.getItem(key)) ?? {}; } catch (_) { /* private mode or damaged draft: start empty */ }
  [...kept].filter(keepable).forEach(field => {
    if (!(field.name in saved)) return;
    if (field.type === "radio") field.checked = field.value === saved[field.name];
    else if (field.type === "checkbox") field.checked = saved[field.name];
    else if (field.value === field.defaultValue) field.value = saved[field.name];
  });
  const store = () => {
    const data = {};
    [...kept].filter(keepable).forEach(field => { if (field.type !== "radio" || field.checked) data[field.name] = valueOf(field); });
    try { localStorage.setItem(key, JSON.stringify(data)); } catch (_) { /* private mode: nothing is kept */ }
  };
  form.addEventListener("input", store);
  form.addEventListener("change", store);
  form.addEventListener("submit", () => { try { localStorage.removeItem(key); } catch (_) { /* private mode */ } });
});

// the sell form asks for the file and the buyer message of a digital product only
document.querySelectorAll("form:has([name=digital])").forEach(form => {
  const sync = () => {
    const digital = form.querySelector("[name=digital]:checked")?.value !== "false";
    form.querySelectorAll("[data-digital-only]").forEach(field => { field.hidden = !digital; });
    form.querySelector("[name=file]").required = digital;
  };
  form.addEventListener("change", e => { if (e.target.name === "digital") sync(); });
  sync();
});

// a YouTube video returns to its poster when it ends, so that the end screen with its suggestions never stays
document.querySelectorAll("iframe[data-youtube]").forEach(frame => {
  const origin = "https://www.youtube-nocookie.com";
  frame.addEventListener("load", () => frame.contentWindow.postMessage(JSON.stringify({ event: "listening" }), origin));
  window.addEventListener("message", e => {
    if (e.origin !== origin || e.source !== frame.contentWindow) return;
    let data;
    try { data = JSON.parse(e.data); } catch (_) { return; }
    if (data.event === "onStateChange" && data.info === 0) frame.src = frame.src;
  });
});

// media of the product forms: images and one video as same-size previews, added through a dialog that asks the kind, then upload or link;
// the form's own file inputs and link fields carry the additions, and hidden inputs carry what an edit removes or makes the cover
const media = document.querySelector("[data-media]");
if (media) {
  const MAX_IMAGES = 6, MAX_IMAGE_BYTES = 5 * 1024 * 1024, MAX_VIDEO_BYTES = 25 * 1024 * 1024;
  const KINDS = {
    image: { title: "Add an image", linkTitle: "Image link", linkHint: "An https link to a JPEG or PNG. It stops showing when its source expires." },
    video: { title: "Add a video", linkTitle: "Video link", linkHint: "A YouTube address or an https link to an MP4 or WebM file. A new video replaces the current one." }
  };
  const YOUTUBE_ID = /(?:youtube(?:-nocookie)?\.com\/(?:watch\?(?:.*&)?v=|embed\/|shorts\/|live\/|v\/)|youtu\.be\/)([A-Za-z0-9_-]{11})/;
  const imageInput = $("photos"), imageLinks = $("photoLinks"), videoInput = $("video"), videoLinkInput = $("videoLink");
  const imagePicker = $("imagePicker"), videoPicker = $("videoPicker"), state = media.querySelector("[data-media-state]");
  const list = media.querySelector("ul"), addTile = list.querySelector(".add");
  const error = media.querySelector("[data-media-error]"), count = media.querySelector("[data-media-count]");
  const dialog = $("mediaDialog"), title = $("mediaTitle"), linkForm = $("mediaLinkForm"), linkInput = $("mediaLink"), linkError = $("mediaLinkError");
  const previews = new Map();
  // what the product already has (the editor), read from the server-rendered items
  let kept = [...list.querySelectorAll("li[data-image-id]")].map(item => ({ id: item.dataset.imageId, src: item.dataset.src }));
  const keptVideo = list.querySelector("li[data-video-src]");
  const hadVideo = Boolean(keptVideo);
  list.querySelectorAll("li[data-image-id], li[data-video-src]").forEach(item => item.remove());
  let images = [], links = imageLinks.value.split("\n").map(line => line.trim()).filter(Boolean);
  let video = videoLinkInput.value.trim() ? { link: videoLinkInput.value.trim() } : keptVideo ? { kept: keptVideo.dataset.videoSrc } : null;
  let removedImages = [], coverImage = null, kind = "image";
  [imageInput, imageLinks, videoInput, videoLinkInput].forEach(field => { field.closest(".field").hidden = true; });

  const say = (element, message) => { element.textContent = message; element.hidden = !message; };
  const imageTotal = () => kept.length + images.length + links.length;
  const previewOf = file => previews.get(file) ?? previews.set(file, URL.createObjectURL(file)).get(file);
  const element = (tag, props) => Object.assign(document.createElement(tag), props);
  const forget = file => { URL.revokeObjectURL(previewOf(file)); previews.delete(file); };

  function tile(preview, name, label, remove) {
    const item = element("li", {}), frame = element("div", { className: "frame" });
    preview.addEventListener("error", () => preview.replaceWith(element("p", { className: "broken", textContent: "Preview unavailable" })));
    frame.append(preview);
    if (remove) {
      const button = element("button", { type: "button", className: "rm", textContent: "✕" });
      button.setAttribute("aria-label", "Remove " + name);
      button.addEventListener("click", () => { remove(); render(); });
      frame.append(button);
    }
    if (label) frame.append(element("span", { className: "cover", textContent: label }));
    item.append(frame);
    return item;
  }

  function imageTile(source, name, isCover, remove) {
    return tile(element("img", { alt: "", referrerPolicy: "no-referrer", src: source }), name, isCover ? "Cover" : "", remove);
  }

  function keptTile(item, index) {
    const tileItem = imageTile(item.src, "image " + (index + 1), index === 0, item.id ? () => { removedImages.push(item.id); kept = kept.filter(k => k !== item); } : null);
    if (index > 0 && item.id) {
      const button = element("button", { type: "button", className: "kind", textContent: "Make cover" });
      button.addEventListener("click", () => { coverImage = item.id; kept = [item, ...kept.filter(k => k !== item)]; render(); });
      tileItem.querySelector(".frame").append(button);
    }
    return tileItem;
  }

  function videoTile() {
    const source = video.file ? previewOf(video.file) : video.link ?? video.kept;
    const youtube = video.file ? null : YOUTUBE_ID.exec(source);
    const preview = youtube ? element("img", { alt: "", referrerPolicy: "no-referrer", src: `https://i.ytimg.com/vi/${youtube[1]}/hqdefault.jpg` })
      : element("video", { muted: true, preload: "metadata", src: source + "#t=0.1" });
    const item = tile(preview, "the video", "", () => { if (video.file) forget(video.file); video = null; });
    item.querySelector(".frame").append(element("span", { className: "kind", textContent: "Video" }));
    return item;
  }

  function hidden(name, value) { return element("input", { type: "hidden", name, value }); }

  function render() {
    const transfer = new DataTransfer();
    images.forEach(file => transfer.items.add(file));
    imageInput.files = transfer.files;
    imageLinks.value = links.join("\n");
    imageLinks.dispatchEvent(new Event("input", { bubbles: true }));
    const videoTransfer = new DataTransfer();
    if (video?.file) videoTransfer.items.add(video.file);
    videoInput.files = videoTransfer.files;
    videoLinkInput.value = video?.link ?? "";
    videoLinkInput.dispatchEvent(new Event("input", { bubbles: true }));
    state.replaceChildren(...removedImages.map(id => hidden("removeImage", id)), ...(coverImage ? [hidden("coverImage", coverImage)] : []), ...(hadVideo && !video ? [hidden("removeVideo", "true")] : []));
    list.querySelectorAll("li:not(.add)").forEach(item => item.remove());
    const first = kept.length === 0 && images.length === 0;
    addTile.before(
      ...kept.map(keptTile),
      ...images.map((file, index) => imageTile(previewOf(file), file.name, kept.length === 0 && index === 0, () => { forget(file); images = images.filter(f => f !== file); })),
      ...links.map((link, index) => imageTile(link, link, first && index === 0, () => { links = links.filter(l => l !== link); })),
      ...(video ? [videoTile()] : []));
    const parts = [imageTotal() && `${imageTotal()} of ${MAX_IMAGES} images`, video && "1 video"].filter(Boolean);
    count.textContent = parts.length ? "· " + parts.join(", ") : "";
  }

  function addImages(picked) {
    const problems = [];
    for (const file of picked) {
      if (!/^image\/(jpeg|png)$/.test(file.type)) problems.push(`${file.name}: JPEG or PNG only.`);
      else if (file.size > MAX_IMAGE_BYTES) problems.push(`${file.name}: 5 MB at most.`);
      else if (imageTotal() >= MAX_IMAGES) { problems.push(`A product has up to ${MAX_IMAGES} images.`); break; }
      else images.push(file);
    }
    say(error, problems.join(" "));
    render();
  }

  function addVideo(file) {
    if (!file) return;
    const problem = !/^video\/(mp4|webm)$/.test(file.type) ? `${file.name}: MP4 or WebM only.` : file.size > MAX_VIDEO_BYTES ? `${file.name}: 25 MB at most.` : "";
    say(error, problem);
    if (problem) return;
    if (video?.file) forget(video.file);
    video = { file };
    render();
  }

  function linkProblem(value) {
    if (!/^https:\/\/[^\s/]+/i.test(value)) return "Start the link with https://.";
    if (kind === "image") return links.includes(value) ? "This link is already added." : imageTotal() >= MAX_IMAGES ? `A product has up to ${MAX_IMAGES} images.` : "";
    return YOUTUBE_ID.test(value) || /\.(mp4|webm|ogv)(\?|#|$)/i.test(value) ? "" : "Use a YouTube address or a link to an MP4 or WebM file.";
  }

  // the dialog: kind, then upload or link, then the link itself
  const steps = [...dialog.querySelectorAll("[data-step]")];
  function show(step) {
    steps.forEach(panel => { panel.hidden = panel.dataset.step !== step; });
    title.textContent = step === "kind" ? "Add media" : step === "source" ? KINDS[kind].title : KINDS[kind].linkTitle;
    dialog.querySelector(`[data-step=${step}]`).querySelector("button, input").focus();
  }
  $("mediaAdd").addEventListener("click", () => { dialog.showModal(); show("kind"); });
  dialog.addEventListener("close", () => { linkInput.value = ""; say(linkError, ""); show("kind"); });
  dialog.addEventListener("click", e => {
    const choice = e.target.closest("[data-kind], [data-source], [data-back]");
    if (!choice) return;
    if (choice.dataset.kind) {
      kind = choice.dataset.kind;
      dialog.querySelector("[data-source-hint]").textContent = kind === "image" ? "Upload images from your device or add an image link." : "Upload a video from your device or add a video link.";
      show("source");
    } else if (choice.dataset.source === "link") {
      linkForm.querySelector("[data-link-label]").textContent = KINDS[kind].linkTitle;
      linkForm.querySelector("[data-link-hint]").textContent = KINDS[kind].linkHint;
      show("link");
    } else if (choice.dataset.source === "upload") {
      dialog.close();
      (kind === "image" ? imagePicker : videoPicker).click();
    } else show(linkForm.hidden ? "kind" : "source");
  });
  imagePicker.addEventListener("change", () => { addImages([...imagePicker.files]); imagePicker.value = ""; });
  videoPicker.addEventListener("change", () => { addVideo(videoPicker.files[0]); videoPicker.value = ""; });
  linkForm.addEventListener("submit", e => {
    e.preventDefault();
    const value = linkInput.value.trim(), problem = linkProblem(value);
    say(linkError, problem);
    if (problem) return;
    if (kind === "image") links.push(value);
    else { if (video?.file) forget(video.file); video = { link: value }; }
    say(error, "");
    render();
    dialog.close();
  });
  render();
}

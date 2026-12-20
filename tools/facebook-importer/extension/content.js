// Adds a MARK button to every post (div[role=article]); a click sends the permalink, text and images to the background worker.
const PERMALINK = /^\/(?:[^/?#]+\/posts\/[\w-]+|permalink\.php\?[^#]*story_fbid=[\w-]+|share\/p\/[\w-]+|[^/?#]+\/(?:videos|reel)\/\d+|groups\/\d+\/(?:posts|permalink)\/\d+)/;
const wait = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

function permalinkOf(href) {
  if (!href) return null;
  const url = new URL(href, location.origin);
  const group = url.search.match(/multi_permalinks=(\d+)/);
  const groupId = url.pathname.match(/^\/groups\/(\d+)/);
  if (group && groupId) return `${location.origin}/groups/${groupId[1]}/posts/${group[1]}/`;
  return PERMALINK.test(url.pathname + (url.pathname.includes("permalink.php") ? url.search : "")) ? url.origin + url.pathname + (url.pathname.includes("permalink.php") ? url.search : "") : null;
}

async function permalinkIn(post) {
  // Facebook shows the real href of the timestamp link only on hover.
  for (const link of post.querySelectorAll("a[href]")) {
    const direct = permalinkOf(link.href);
    if (direct) return direct;
  }
  const stamp = post.querySelector("a[href^='?__cft__'], a[href*='__cft__']");
  if (stamp) {
    stamp.dispatchEvent(new MouseEvent("mouseover", { bubbles: true }));
    await wait(600);
    return permalinkOf(stamp.href);
  }
  return permalinkOf(location.href);
}

async function mark(post, button) {
  button.textContent = "…";
  post.querySelectorAll("div[role=button]").forEach((e) => { if (/^(…|\.\.\.)?\s*(voir|afficher) plus$|^see more$/i.test(e.innerText.trim())) e.click(); });
  await wait(400);
  const url = await permalinkIn(post);
  const text = post.innerText.replace(/\bMARK(ED)?\b\s*$/m, "").trim();
  const imageUrls = [...new Set([...post.querySelectorAll("img[src*='scontent']")].map((img) => img.src))];
  if (!url) return finish(button, "error", "NO LINK");
  chrome.runtime.sendMessage({ url, text, imageUrls }, (result) => {
    finish(button, result && result.ok ? "done" : "error", result && result.ok ? "MARKED" : (result && result.message) || "ERROR");
  });
}

function finish(button, state, label) {
  button.dataset.state = state;
  button.textContent = label;
  if (state === "error") setTimeout(() => { button.dataset.state = ""; button.textContent = "MARK"; }, 4000);
}

function decorate(post) {
  if (post.dataset.mafoakaMark) return;
  post.dataset.mafoakaMark = "1";
  post.style.position = post.style.position || "relative";
  const button = document.createElement("button");
  button.className = "mafoaka-mark";
  button.type = "button";
  button.textContent = "MARK";
  button.addEventListener("click", (event) => { event.stopPropagation(); mark(post, button); });
  post.appendChild(button);
}

const scan = () => document.querySelectorAll("div[role=article]").forEach(decorate);
new MutationObserver(scan).observe(document.body, { childList: true, subtree: true });
scan();

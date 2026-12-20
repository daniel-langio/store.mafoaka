const owner = document.getElementById("owner");
const port = document.getElementById("port");
const status = document.getElementById("status");

chrome.storage.sync.get({ owner: "", port: 8765 }, (saved) => { owner.value = saved.owner; port.value = saved.port; check(); });
for (const input of [owner, port]) input.addEventListener("change", () => chrome.storage.sync.set({ owner: owner.value.trim(), port: Number(port.value) || 8765 }, check));

function check() {
  fetch(`http://127.0.0.1:${port.value}/ping`).then(() => { status.textContent = "fbimport serve: connected"; }, () => { status.textContent = "fbimport serve: not running"; });
}

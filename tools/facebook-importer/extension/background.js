// The service worker sends the post: a content script on facebook.com cannot call the local server (cross-origin).
chrome.runtime.onMessage.addListener((message, _sender, reply) => {
  chrome.storage.sync.get({ owner: "", port: 8765 }, async ({ owner, port }) => {
    try {
      const response = await fetch(`http://127.0.0.1:${port}/mark`, {
        method: "POST",
        headers: { "Content-Type": "application/json", "X-Fbimport": "1" },
        body: JSON.stringify({ ...message, owner }),
      });
      const body = await response.json().catch(() => ({}));
      reply({ ok: response.ok, message: body.message });
    } catch (error) {
      reply({ ok: false, message: "fbimport serve is not running" });
    }
  });
  return true;
});

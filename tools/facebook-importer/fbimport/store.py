import json
import urllib.error
import urllib.request
import uuid

from .product import source_of

PAGE_SIZE = 500


class StoreError(Exception):
    def __init__(self, status, message):
        super().__init__(str(status) + " " + message)
        self.status = status


class Store:
    """The /v1 API of the store with a bearer API key."""

    def __init__(self, base_url, api_key):
        self.base_url = base_url.rstrip("/")
        self.api_key = api_key

    def _call(self, method, path, body=None, content_type="application/json"):
        request = urllib.request.Request(self.base_url + path, data=body, method=method,
                                         headers={"Authorization": "Bearer " + self.api_key, "Accept": "application/json", "Content-Type": content_type})
        try:
            with urllib.request.urlopen(request, timeout=60) as response:
                return json.loads(response.read().decode("utf-8") or "null")
        except urllib.error.HTTPError as error:
            try:
                message = json.loads(error.read().decode("utf-8")).get("message", error.reason)
            except ValueError:
                message = str(error.reason)
            raise StoreError(error.code, message) from error

    def imported_sources(self):
        """The post URLs of the products already in the store, read from the end of their descriptions."""
        sources, page = set(), 1
        while True:
            products = self._call("GET", "/v1/products?page=%d&pageSize=%d" % (page, PAGE_SIZE))
            sources.update(filter(None, (source_of(product.get("description")) for product in products)))
            if len(products) < PAGE_SIZE:
                return sources
            page += 1

    def create_product(self, draft):
        return self._call("POST", "/v1/products", json.dumps(draft.payload()).encode("utf-8"))["id"]

    def add_image(self, product_id, data, content_type):
        boundary = uuid.uuid4().hex
        extension = "png" if content_type == "image/png" else "jpg"
        body = (("--%s\r\nContent-Disposition: form-data; name=\"image\"; filename=\"photo.%s\"\r\nContent-Type: %s\r\n\r\n" % (boundary, extension, content_type)).encode("utf-8")
                + data + ("\r\n--%s--\r\n" % boundary).encode("utf-8"))
        return self._call("POST", "/v1/products/%s/images" % product_id, body, "multipart/form-data; boundary=" + boundary)

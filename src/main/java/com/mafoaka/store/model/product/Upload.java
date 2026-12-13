package com.mafoaka.store.model.product;

/** A file received with a product: its client-side name and its bytes. */
public record Upload(String fileName, byte[] content) {
    public long size() { return content.length; }
}

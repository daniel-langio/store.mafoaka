package com.mafoaka.store.model.order;

import java.io.InputStream;

/** A purchased file ready to stream, with the receipt stamped into a zip. */
public record DownloadContent(String fileName, InputStream content, String receipt) {
    public boolean zip() { return fileName.toLowerCase().endsWith(".zip"); }
}

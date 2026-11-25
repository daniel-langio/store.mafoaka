package com.mafoaka.store;

import static org.junit.jupiter.api.Assertions.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import org.junit.jupiter.api.Test;

class DownloadTest {
    @Test void zipKeepsEntriesAndGainsReceipt() throws Exception {
        var src = new ByteArrayOutputStream();
        try (var z = new ZipOutputStream(src)) { z.putNextEntry(new ZipEntry("a.txt")); z.write("hello".getBytes()); z.closeEntry(); }
        var out = new ByteArrayOutputStream();
        DownloadController.copyWithReceipt(new ByteArrayInputStream(src.toByteArray()), out, "Licensed to x@y.z");
        Map<String, String> got = new HashMap<>();
        try (var zi = new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))) {
            for (ZipEntry e; (e = zi.getNextEntry()) != null; ) got.put(e.getName(), new String(zi.readAllBytes()));
        }
        assertEquals("hello", got.get("a.txt"));
        assertEquals("Licensed to x@y.z", got.get("PURCHASE-RECEIPT.txt"));
    }
}

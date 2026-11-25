package com.mafoaka.store;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** One single-use, expiring download link of a purchased file. Created with the order, armed (expiresAt set) once paid. */
@Entity
public class Download {
    @Id @GeneratedValue(strategy = GenerationType.UUID) UUID id;
    String token;
    UUID orderId;
    String productName, fileKey, fileName; // snapshot: survives the seller deleting the product
    Instant expiresAt;
    boolean used;

    protected Download() {}
    Download(String token, UUID orderId, String productName, String fileKey, String fileName) {
        this.token = token; this.orderId = orderId; this.productName = productName; this.fileKey = fileKey; this.fileName = fileName;
    }
    public String getProductName() { return productName; }
    public String getToken() { return token; }
    public boolean isUsable() { return !used && expiresAt != null && expiresAt.isAfter(Instant.now()); }
}

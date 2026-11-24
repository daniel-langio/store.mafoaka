package com.mafoaka.store;

import java.util.UUID;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity @Table(name = "orders")
public class OrderRecord {
    @Id @GeneratedValue(strategy = GenerationType.UUID) UUID id;
    UUID userId; // null for guest checkout
    String customerName;
    String email;
    BigDecimal total;
    Instant createdAt = Instant.now();
    String status = "PENDING"; // PENDING | PAID | FAILED
    Long amountMga;
    String notificationToken;
    String payUrl;
    @Column(columnDefinition = "text") String delivery; // snapshot of what to email once paid

    protected OrderRecord() {}
    OrderRecord(UUID userId, String customerName, String email, BigDecimal total) {
        this.userId = userId; this.customerName = customerName; this.email = email; this.total = total;
    }
    public UUID getId() { return id; }
    public BigDecimal getTotal() { return total; }
    public String getStatus() { return status; }
    public String getDelivery() { return delivery; }
    public String getPayUrl() { return payUrl; }
}

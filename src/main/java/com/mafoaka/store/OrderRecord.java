package com.mafoaka.store;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity @Table(name = "orders")
public class OrderRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    String customerName;
    String email;
    BigDecimal total;
    Instant createdAt = Instant.now();

    protected OrderRecord() {}
    OrderRecord(String customerName, String email, BigDecimal total) {
        this.customerName = customerName; this.email = email; this.total = total;
    }
    public Long getId() { return id; }
    public BigDecimal getTotal() { return total; }
}

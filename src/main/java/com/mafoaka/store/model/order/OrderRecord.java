package com.mafoaka.store.model.order;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A checkout; userId is null for a guest, delivery is the snapshot of what to email once paid. */
@Entity @Table(name = "orders")
public class OrderRecord {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private final UUID id;
    private final UUID userId;
    private final String customerName;
    private final String email;
    private final BigDecimal total;
    private final Instant createdAt;
    @Enumerated(EnumType.STRING) private final OrderStatus status;
    private final Long amountMga;
    private final String notificationToken;
    private final String payUrl;
    @Column(columnDefinition = "text") private final String delivery;

    protected OrderRecord() {
        this.id = null;
        this.userId = null;
        this.customerName = null;
        this.email = null;
        this.total = null;
        this.createdAt = null;
        this.status = null;
        this.amountMga = null;
        this.notificationToken = null;
        this.payUrl = null;
        this.delivery = null;
    }

    private OrderRecord(Builder b) {
        this.id = b.id;
        this.userId = b.userId;
        this.customerName = b.customerName;
        this.email = b.email;
        this.total = b.total;
        this.createdAt = b.createdAt;
        this.status = b.status;
        this.amountMga = b.amountMga;
        this.notificationToken = b.notificationToken;
        this.payUrl = b.payUrl;
        this.delivery = b.delivery;
    }

    public static Builder builder() { return new Builder(); }

    public Builder toBuilder() { return new Builder(this); }

    public UUID id() { return id; }
    public UUID userId() { return userId; }
    public String customerName() { return customerName; }
    public String email() { return email; }
    public BigDecimal total() { return total; }
    public Instant createdAt() { return createdAt; }
    public OrderStatus status() { return status; }
    public Long amountMga() { return amountMga; }
    public String notificationToken() { return notificationToken; }
    public String payUrl() { return payUrl; }
    public String delivery() { return delivery; }

    @Override public boolean equals(Object o) { return o instanceof OrderRecord other && id != null && id.equals(other.id); }
    @Override public int hashCode() { return getClass().hashCode(); }

    public static final class Builder {
        private UUID id;
        private UUID userId;
        private String customerName;
        private String email;
        private BigDecimal total;
        private Instant createdAt = Instant.now();
        private OrderStatus status = OrderStatus.PENDING;
        private Long amountMga;
        private String notificationToken;
        private String payUrl;
        private String delivery;

        private Builder() { }

        private Builder(OrderRecord s) {
            this.id = s.id;
            this.userId = s.userId;
            this.customerName = s.customerName;
            this.email = s.email;
            this.total = s.total;
            this.createdAt = s.createdAt;
            this.status = s.status;
            this.amountMga = s.amountMga;
            this.notificationToken = s.notificationToken;
            this.payUrl = s.payUrl;
            this.delivery = s.delivery;
        }

        public Builder id(UUID id) { this.id = id; return this; }
        public Builder userId(UUID userId) { this.userId = userId; return this; }
        public Builder customerName(String customerName) { this.customerName = customerName; return this; }
        public Builder email(String email) { this.email = email; return this; }
        public Builder total(BigDecimal total) { this.total = total; return this; }
        public Builder createdAt(Instant createdAt) { this.createdAt = createdAt; return this; }
        public Builder status(OrderStatus status) { this.status = status; return this; }
        public Builder amountMga(Long amountMga) { this.amountMga = amountMga; return this; }
        public Builder notificationToken(String notificationToken) { this.notificationToken = notificationToken; return this; }
        public Builder payUrl(String payUrl) { this.payUrl = payUrl; return this; }
        public Builder delivery(String delivery) { this.delivery = delivery; return this; }

        public OrderRecord build() { return new OrderRecord(this); }
    }
}

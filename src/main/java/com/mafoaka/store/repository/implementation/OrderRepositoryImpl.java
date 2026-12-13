package com.mafoaka.store.repository.implementation;

import com.mafoaka.store.model.order.OrderRecord;
import com.mafoaka.store.repository.OrderRepository;
import com.mafoaka.store.repository.jpa.JpaOrderRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class OrderRepositoryImpl implements OrderRepository {
    private final JpaOrderRepository jpa;

    OrderRepositoryImpl(JpaOrderRepository jpa) { this.jpa = jpa; }

    @Override public Optional<OrderRecord> findById(UUID id) { return jpa.findById(id); }

    @Override public OrderRecord save(OrderRecord order) { return jpa.save(order); }
}

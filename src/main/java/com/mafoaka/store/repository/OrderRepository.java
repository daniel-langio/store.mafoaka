package com.mafoaka.store.repository;

import com.mafoaka.store.model.order.OrderRecord;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository {
    Optional<OrderRecord> findById(UUID id);

    OrderRecord save(OrderRecord order);
}

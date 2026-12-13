package com.mafoaka.store.repository.jpa;

import com.mafoaka.store.model.order.OrderRecord;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaOrderRepository extends JpaRepository<OrderRecord, UUID> { }

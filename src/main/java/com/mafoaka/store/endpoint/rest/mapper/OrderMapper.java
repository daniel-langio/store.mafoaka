package com.mafoaka.store.endpoint.rest.mapper;

import com.mafoaka.store.endpoint.rest.model.order.Download;
import com.mafoaka.store.endpoint.rest.model.order.Order;
import com.mafoaka.store.model.order.OrderRecord;
import com.mafoaka.store.model.order.OrderStatus;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;

@Component
public class OrderMapper {
    /** The sellers' message is for the buyer of a paid order only. */
    public Order toRest(OrderRecord order) {
        return new Order(order.id(), order.status().name(), order.total().setScale(0, RoundingMode.HALF_UP).longValue(), order.customerName(), order.email(),
                order.createdAt(), order.payUrl(), order.status() == OrderStatus.PAID ? order.deliveryText() : null);
    }

    public Download toRest(com.mafoaka.store.model.order.Download download) {
        return new Download(download.productName(), download.fileName(), "/v1/downloads/" + download.token(), download.expiresAt(), download.used());
    }
}

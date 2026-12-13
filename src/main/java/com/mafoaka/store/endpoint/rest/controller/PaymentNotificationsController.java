package com.mafoaka.store.endpoint.rest.controller;

import com.mafoaka.store.endpoint.rest.mapper.OrderMapper;
import com.mafoaka.store.endpoint.rest.mapper.PaymentNotificationMapper;
import com.mafoaka.store.endpoint.rest.model.order.Order;
import com.mafoaka.store.endpoint.rest.model.order.PaymentNotification;
import com.mafoaka.store.endpoint.rest.validator.order.PapiSignatureValidator;
import com.mafoaka.store.endpoint.rest.validator.order.PaymentNotificationValidator;
import com.mafoaka.store.service.order.OrderService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PaymentNotificationsController {
    private final OrderService orders;
    private final OrderMapper orderMapper;
    private final PaymentNotificationMapper notificationMapper;
    private final PapiSignatureValidator signatureValidator;
    private final PaymentNotificationValidator validator;

    public PaymentNotificationsController(OrderService orders, OrderMapper orderMapper, PaymentNotificationMapper notificationMapper,
                                          PapiSignatureValidator signatureValidator, PaymentNotificationValidator validator) {
        this.orders = orders; this.orderMapper = orderMapper; this.notificationMapper = notificationMapper; this.signatureValidator = signatureValidator; this.validator = validator;
    }

    @PostMapping("/v1/payment-notifications")
    public Order createPaymentNotification(@RequestBody byte[] body, @RequestHeader(value = "X-Papi-Signature", required = false) String signature) {
        signatureValidator.validate(body, signature);
        PaymentNotification notification = notificationMapper.toRest(body);
        validator.validate(notification);
        return orderMapper.toRest(orders.applyNotification(notification.merchantPaymentReference(), notification.notificationToken(), notification.paymentStatus()));
    }
}

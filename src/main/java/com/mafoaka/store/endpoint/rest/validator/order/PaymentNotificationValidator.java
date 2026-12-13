package com.mafoaka.store.endpoint.rest.validator.order;

import com.mafoaka.store.endpoint.rest.model.order.PaymentNotification;
import com.mafoaka.store.exception.BadRequestException;
import org.springframework.stereotype.Component;

@Component
public class PaymentNotificationValidator {
    public void validate(PaymentNotification notification) {
        if (notification == null || notification.merchantPaymentReference() == null || notification.notificationToken() == null || notification.paymentStatus() == null)
            throw new BadRequestException("merchantPaymentReference, notificationToken and paymentStatus are required.");
    }
}

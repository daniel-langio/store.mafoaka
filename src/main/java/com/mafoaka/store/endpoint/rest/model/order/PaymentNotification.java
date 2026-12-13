package com.mafoaka.store.endpoint.rest.model.order;

import com.mafoaka.store.model.order.PaymentStatus;
import java.util.UUID;

public record PaymentNotification(UUID merchantPaymentReference, String notificationToken, PaymentStatus paymentStatus) { }

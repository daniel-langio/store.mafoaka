package com.mafoaka.store.endpoint.rest.controller;

import static java.util.UUID.randomUUID;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.mapper.OrderMapper;
import com.mafoaka.store.endpoint.rest.mapper.PaymentNotificationMapper;
import com.mafoaka.store.endpoint.rest.validator.order.PapiSignatureValidator;
import com.mafoaka.store.endpoint.rest.validator.order.PaymentNotificationValidator;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.order.OrderRecord;
import com.mafoaka.store.model.order.OrderStatus;
import com.mafoaka.store.model.order.PaymentStatus;
import com.mafoaka.store.service.order.OrderService;
import com.mafoaka.store.service.order.Papi;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

class PaymentNotificationsControllerTest extends RestTestSupport {
    private final OrderService orders = mock(OrderService.class);
    private final Papi papi = mock(Papi.class);
    private final MockMvc mvc = mvc(new PaymentNotificationsController(orders, new OrderMapper(), new PaymentNotificationMapper(), new PapiSignatureValidator(papi),
            new PaymentNotificationValidator()));

    private String notification(UUID reference) {
        return "{\"merchantPaymentReference\":\"" + reference + "\",\"notificationToken\":\"tok\",\"paymentStatus\":\"SUCCESS\"}";
    }

    @Test void appliesASignedNotificationAndReturnsTheOrder() throws Exception {
        UUID id = randomUUID();
        when(papi.verify(any(byte[].class), eq("sig"))).thenReturn(true);
        when(orders.applyNotification(id, "tok", PaymentStatus.SUCCESS)).thenReturn(OrderRecord.builder().id(id).status(OrderStatus.PAID).total(BigDecimal.TEN).build());
        mvc.perform(post("/v1/payment-notifications").header("X-Papi-Signature", "sig").contentType(MediaType.APPLICATION_JSON).content(notification(id)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAID"));
    }

    @Test void refusesABadSignature() throws Exception {
        mvc.perform(post("/v1/payment-notifications").contentType(MediaType.APPLICATION_JSON).content(notification(randomUUID())))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        verifyNoInteractions(orders);
    }

    @Test void refusesAnInvalidBodyAndAnUnknownOrder() throws Exception {
        UUID id = randomUUID();
        when(papi.verify(any(byte[].class), eq("sig"))).thenReturn(true);
        mvc.perform(post("/v1/payment-notifications").header("X-Papi-Signature", "sig").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());
        mvc.perform(post("/v1/payment-notifications").header("X-Papi-Signature", "sig").contentType(MediaType.APPLICATION_JSON).content("nope")).andExpect(status().isBadRequest());
        when(orders.applyNotification(id, "tok", PaymentStatus.SUCCESS)).thenThrow(new NotFoundException("Order " + id + " does not exist."));
        mvc.perform(post("/v1/payment-notifications").header("X-Papi-Signature", "sig").contentType(MediaType.APPLICATION_JSON).content(notification(id))).andExpect(status().isNotFound());
    }
}

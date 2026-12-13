package com.mafoaka.store.endpoint.rest.mapper;

import com.mafoaka.store.endpoint.rest.model.order.PaymentNotification;
import com.mafoaka.store.exception.BadRequestException;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class PaymentNotificationMapper {
    private final JsonMapper json = JsonMapper.builder().build();

    public PaymentNotification toRest(byte[] body) {
        try { return json.readValue(body, PaymentNotification.class); }
        catch (JacksonException e) { throw new BadRequestException("The notification is not valid JSON of a payment notification."); }
    }
}

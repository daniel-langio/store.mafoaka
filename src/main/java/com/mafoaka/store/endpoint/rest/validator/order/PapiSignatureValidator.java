package com.mafoaka.store.endpoint.rest.validator.order;

import com.mafoaka.store.exception.UnauthorizedException;
import com.mafoaka.store.service.order.Papi;
import org.springframework.stereotype.Component;

@Component
public class PapiSignatureValidator {
    private final Papi papi;

    public PapiSignatureValidator(Papi papi) { this.papi = papi; }

    public void validate(byte[] body, String signature) {
        if (!papi.verify(body, signature)) throw new UnauthorizedException("The signature is missing, wrong or older than 5 minutes.");
    }
}

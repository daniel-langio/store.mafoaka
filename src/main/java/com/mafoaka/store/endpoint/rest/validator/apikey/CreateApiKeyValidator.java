package com.mafoaka.store.endpoint.rest.validator.apikey;

import com.mafoaka.store.endpoint.rest.model.apikey.CreateApiKey;
import com.mafoaka.store.exception.BadRequestException;
import org.springframework.stereotype.Component;

@Component
public class CreateApiKeyValidator {
    public void validate(CreateApiKey key) {
        if (key == null) throw new BadRequestException("The API key is required.");
        String name = key.name() == null ? "" : key.name().trim();
        if (name.isEmpty() || name.length() > 60) throw new BadRequestException("Name must be 1-60 characters.");
    }
}

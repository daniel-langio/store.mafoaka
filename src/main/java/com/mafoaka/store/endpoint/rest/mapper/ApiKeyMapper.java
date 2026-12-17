package com.mafoaka.store.endpoint.rest.mapper;

import com.mafoaka.store.endpoint.rest.model.apikey.ApiKey;
import com.mafoaka.store.endpoint.rest.model.apikey.CreatedApiKey;
import org.springframework.stereotype.Component;

@Component
public class ApiKeyMapper {
    public ApiKey toRest(com.mafoaka.store.model.apikey.ApiKey key) { return new ApiKey(key.id(), key.name(), key.hint(), key.createdAt(), key.revokedAt()); }

    public CreatedApiKey toRest(com.mafoaka.store.model.apikey.CreatedApiKey created) {
        com.mafoaka.store.model.apikey.ApiKey key = created.apiKey();
        return new CreatedApiKey(key.id(), key.name(), key.hint(), key.createdAt(), created.key());
    }
}

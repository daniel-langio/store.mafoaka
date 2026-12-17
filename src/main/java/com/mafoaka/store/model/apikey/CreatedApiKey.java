package com.mafoaka.store.model.apikey;

/** A key just created: the only moment its value exists in clear. */
public record CreatedApiKey(ApiKey apiKey, String key) { }

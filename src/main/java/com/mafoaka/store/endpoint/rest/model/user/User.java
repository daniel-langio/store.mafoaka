package com.mafoaka.store.endpoint.rest.model.user;

import java.util.UUID;

public record User(UUID id, String displayName, String role) { }

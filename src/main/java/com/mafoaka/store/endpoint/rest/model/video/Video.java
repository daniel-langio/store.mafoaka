package com.mafoaka.store.endpoint.rest.model.video;

import java.time.Instant;

public record Video(String kind, String src, Instant deletedAt) { }

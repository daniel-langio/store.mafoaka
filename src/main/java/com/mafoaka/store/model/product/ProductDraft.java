package com.mafoaka.store.model.product;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ProductDraft(UUID ownerId, String name, String category, BigDecimal price, String color, String description,
                           String deliveryText, Upload file, List<Upload> photos, String sourceUrl, List<String> photoLinks, Upload video, String videoLink) { }

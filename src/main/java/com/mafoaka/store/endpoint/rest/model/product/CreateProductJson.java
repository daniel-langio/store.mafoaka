package com.mafoaka.store.endpoint.rest.model.product;

import java.math.BigDecimal;
import java.util.List;

public record CreateProductJson(String name, String category, BigDecimal price, String color, String description, String deliveryText, String sourceUrl, List<String> photoLinks, String videoLink) { }

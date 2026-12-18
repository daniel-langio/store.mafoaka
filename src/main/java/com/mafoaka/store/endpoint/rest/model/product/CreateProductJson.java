package com.mafoaka.store.endpoint.rest.model.product;

import java.math.BigDecimal;

public record CreateProductJson(String name, String category, BigDecimal price, String color, String description, String delivery, String sourceUrl) { }

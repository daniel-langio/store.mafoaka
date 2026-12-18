package com.mafoaka.store.endpoint.rest.model.product;

import java.math.BigDecimal;

public record UpdateProduct(String name, String category, BigDecimal price, String description, String color, String sourceUrl) { }

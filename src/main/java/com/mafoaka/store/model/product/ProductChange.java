package com.mafoaka.store.model.product;

import java.math.BigDecimal;

/** What changes in a product: a null field stays as it is, an empty description or source URL removes it. */
public record ProductChange(String name, String category, BigDecimal price, String description, String color, String sourceUrl) { }

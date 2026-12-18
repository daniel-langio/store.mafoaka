package com.mafoaka.store.model.product;

import java.util.Arrays;
import java.util.Optional;

/** The attributes a product list can be filtered on, by the key used in `f=key:value`. */
public enum ProductAttribute {
    CATEGORY("category"), SELLER("seller"), DIGITAL("digital"), COLOR("color");

    private final String key;

    ProductAttribute(String key) { this.key = key; }

    public String key() { return key; }

    public static Optional<ProductAttribute> byKey(String key) { return Arrays.stream(values()).filter(attribute -> attribute.key.equalsIgnoreCase(key)).findFirst(); }
}

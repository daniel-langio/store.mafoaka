package com.mafoaka.store.model.cart;

import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Guest cart kept in the HTTP session: productId to quantity. */
public class Cart implements Serializable {
    private final Map<UUID, Integer> quantityByProductId = new LinkedHashMap<>();

    public void add(UUID productId, int quantity) { quantityByProductId.merge(productId, quantity, Integer::sum); }

    public void remove(UUID productId) { quantityByProductId.remove(productId); }

    public void clear() { quantityByProductId.clear(); }

    public Map<UUID, Integer> quantityByProductId() { return Collections.unmodifiableMap(quantityByProductId); }
}

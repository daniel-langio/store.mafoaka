package com.mafoaka.store;

import java.util.UUID;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/** Session cart: productId -> quantity. */
public class Cart implements Serializable {
    final Map<UUID, Integer> lines = new LinkedHashMap<>();
    void add(UUID id) { lines.merge(id, 1, Integer::sum); }
    void remove(UUID id) { lines.remove(id); }
    int count() { return lines.values().stream().mapToInt(Integer::intValue).sum(); }
    public Map<UUID, Integer> getLines() { return lines; }
    public int getCount() { return count(); }
}

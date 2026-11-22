package com.mafoaka.store;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/** Session cart: productId -> quantity. */
public class Cart implements Serializable {
    final Map<Long, Integer> lines = new LinkedHashMap<>();
    void add(Long id) { lines.merge(id, 1, Integer::sum); }
    void remove(Long id) { lines.remove(id); }
    int count() { return lines.values().stream().mapToInt(Integer::intValue).sum(); }
    public Map<Long, Integer> getLines() { return lines; }
    public int getCount() { return count(); }
}

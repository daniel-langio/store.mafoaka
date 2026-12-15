package com.mafoaka.store.model.product;

import java.util.UUID;

/** What an action did to one product: the product afterwards (the deleted one for a delete), or the reason it was not done. */
public record ProductActionResult(UUID productId, ProductAction action, Product product, String error) { }

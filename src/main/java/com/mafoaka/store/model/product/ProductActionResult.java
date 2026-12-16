package com.mafoaka.store.model.product;

import com.mafoaka.store.exception.ApiException;
import java.util.UUID;

/** What an action did to one product: the product afterwards (the deleted one for a delete), or the exception that says why it was not done. */
public record ProductActionResult(UUID productId, ProductAction action, Product product, ApiException error) { }

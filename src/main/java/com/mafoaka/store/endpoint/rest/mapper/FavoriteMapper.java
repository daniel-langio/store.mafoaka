package com.mafoaka.store.endpoint.rest.mapper;

import com.mafoaka.store.endpoint.rest.model.favorite.Favorite;
import com.mafoaka.store.endpoint.rest.model.product.Product;
import org.springframework.stereotype.Component;

@Component
public class FavoriteMapper {
    public Favorite toRest(Product product) { return new Favorite(product.id(), product); }
}

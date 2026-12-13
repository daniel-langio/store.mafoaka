package com.mafoaka.store.endpoint.rest.validator.favorite;

import com.mafoaka.store.endpoint.rest.model.favorite.CreateFavorite;
import com.mafoaka.store.exception.BadRequestException;
import org.springframework.stereotype.Component;

@Component
public class CreateFavoriteValidator {
    public void validate(CreateFavorite favorite) {
        if (favorite == null || favorite.productId() == null) throw new BadRequestException("productId is required.");
    }
}

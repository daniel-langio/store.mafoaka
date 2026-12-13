package com.mafoaka.store.endpoint.rest.controller;

import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.rest.mapper.FavoriteMapper;
import com.mafoaka.store.endpoint.rest.mapper.ProductMapper;
import com.mafoaka.store.endpoint.rest.model.favorite.CreateFavorite;
import com.mafoaka.store.endpoint.rest.model.favorite.Favorite;
import com.mafoaka.store.endpoint.rest.validator.PageValidator;
import com.mafoaka.store.endpoint.rest.validator.favorite.CreateFavoriteValidator;
import com.mafoaka.store.service.FavoriteService;
import com.mafoaka.store.service.product.ProductService;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/favorites")
public class FavoritesController {
    private final FavoriteService favorites;
    private final ProductService products;
    private final FavoriteMapper favoriteMapper;
    private final ProductMapper productMapper;
    private final CreateFavoriteValidator validator;
    private final PageValidator pageValidator;
    private final CurrentUser currentUser;

    public FavoritesController(FavoriteService favorites, ProductService products, FavoriteMapper favoriteMapper, ProductMapper productMapper,
                               CreateFavoriteValidator validator, PageValidator pageValidator, CurrentUser currentUser) {
        this.favorites = favorites; this.products = products; this.favoriteMapper = favoriteMapper; this.productMapper = productMapper;
        this.validator = validator; this.pageValidator = pageValidator; this.currentUser = currentUser;
    }

    private Favorite toRest(com.mafoaka.store.model.Favorite favorite) {
        com.mafoaka.store.model.product.Product product = products.get(favorite.productId());
        return favoriteMapper.toRest(productMapper.toRest(product, products.gallery(product)));
    }

    @GetMapping
    public List<Favorite> listFavorites(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int pageSize, Principal principal) {
        UUID userId = currentUser.require(principal).id();
        pageValidator.validate(page, pageSize);
        return favorites.list(userId, page, pageSize).stream().map(this::toRest).toList();
    }

    @PostMapping
    public Favorite createFavorite(@RequestBody(required = false) CreateFavorite favorite, Principal principal) {
        UUID userId = currentUser.require(principal).id();
        validator.validate(favorite);
        return toRest(favorites.add(userId, favorite.productId()));
    }

    @DeleteMapping("/{productId}")
    public Favorite deleteFavorite(@PathVariable UUID productId, Principal principal) {
        return toRest(favorites.remove(currentUser.require(principal).id(), productId));
    }
}

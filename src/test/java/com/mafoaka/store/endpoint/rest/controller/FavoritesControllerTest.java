package com.mafoaka.store.endpoint.rest.controller;

import static java.util.UUID.randomUUID;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.mapper.FavoriteMapper;
import com.mafoaka.store.endpoint.rest.mapper.ProductMapper;
import com.mafoaka.store.endpoint.rest.validator.PageValidator;
import com.mafoaka.store.endpoint.rest.validator.favorite.CreateFavoriteValidator;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.Favorite;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.FavoriteService;
import com.mafoaka.store.service.product.ProductService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

class FavoritesControllerTest extends RestTestSupport {
    private final FavoriteService favorites = mock(FavoriteService.class);
    private final ProductService products = mock(ProductService.class);
    private final MockMvc mvc = mvc(new FavoritesController(favorites, products, new FavoriteMapper(), new ProductMapper(), new CreateFavoriteValidator(),
            new PageValidator(), currentUser));
    private final AppUser user = AppUser.builder().id(randomUUID()).build();

    private Product product(UUID id) {
        Product product = Product.builder().id(id).name("Zine").price(new BigDecimal("1000")).color("#89b2c4").build();
        when(products.get(id)).thenReturn(product);
        when(products.gallery(product)).thenReturn(List.of());
        return product;
    }

    @Test void listsThePageOfFavoritesWithTheirProducts() throws Exception {
        UUID productId = randomUUID();
        signIn(user);
        product(productId);
        when(favorites.list(user.id(), 1, 20)).thenReturn(List.of(Favorite.builder().productId(productId).build()));
        mvc.perform(get("/v1/favorites").principal(principal)).andExpect(status().isOk()).andExpect(jsonPath("$[0].productId").value(productId.toString()))
                .andExpect(jsonPath("$[0].product.name").value("Zine"));
    }

    @Test void listRefusesAGuestAndABadPage() throws Exception {
        mvc.perform(get("/v1/favorites")).andExpect(status().isUnauthorized());
        signIn(user);
        mvc.perform(get("/v1/favorites").param("page", "0").principal(principal)).andExpect(status().isBadRequest());
    }

    @Test void addsAFavorite() throws Exception {
        UUID productId = randomUUID();
        signIn(user);
        product(productId);
        when(favorites.add(user.id(), productId)).thenReturn(Favorite.builder().productId(productId).build());
        mvc.perform(post("/v1/favorites").contentType(MediaType.APPLICATION_JSON).content("{\\"productId\\":\\"" + productId + "\\"}").principal(principal))
                .andExpect(status().isOk()).andExpect(jsonPath("$.productId").value(productId.toString()));
    }

    @Test void addRefusesAGuestAnInvalidBodyAndAnUnknownProduct() throws Exception {
        UUID productId = randomUUID();
        mvc.perform(post("/v1/favorites").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        signIn(user);
        mvc.perform(post("/v1/favorites").contentType(MediaType.APPLICATION_JSON).content("{}").principal(principal)).andExpect(status().isBadRequest());
        when(favorites.add(user.id(), productId)).thenThrow(new NotFoundException("Product " + productId + " does not exist."));
        mvc.perform(post("/v1/favorites").contentType(MediaType.APPLICATION_JSON).content("{\\"productId\\":\\"" + productId + "\\"}").principal(principal))
                .andExpect(status().isNotFound());
    }

    @Test void removesAFavoriteAndReturnsIt() throws Exception {
        UUID productId = randomUUID(), absent = randomUUID();
        signIn(user);
        product(productId);
        when(favorites.remove(user.id(), productId)).thenReturn(Favorite.builder().productId(productId).build());
        when(favorites.remove(user.id(), absent)).thenThrow(new NotFoundException("Product " + absent + " is not in the favorites."));
        mvc.perform(delete("/v1/favorites/" + productId).principal(principal)).andExpect(status().isOk()).andExpect(jsonPath("$.productId").value(productId.toString()));
        mvc.perform(delete("/v1/favorites/" + absent).principal(principal)).andExpect(status().isNotFound());
        mvc.perform(delete("/v1/favorites/" + productId)).andExpect(status().isUnauthorized());
    }
}

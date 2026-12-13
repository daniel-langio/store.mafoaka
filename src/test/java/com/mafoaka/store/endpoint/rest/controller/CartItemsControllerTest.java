package com.mafoaka.store.endpoint.rest.controller;

import static java.util.UUID.randomUUID;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.SessionCart;
import com.mafoaka.store.endpoint.rest.mapper.CartMapper;
import com.mafoaka.store.endpoint.rest.mapper.ProductMapper;
import com.mafoaka.store.endpoint.rest.validator.PageValidator;
import com.mafoaka.store.endpoint.rest.validator.cart.CreateCartItemValidator;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.cart.Cart;
import com.mafoaka.store.model.cart.CartLine;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.cart.CartService;
import com.mafoaka.store.service.product.ProductService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

class CartItemsControllerTest extends RestTestSupport {
    private final CartService cart = mock(CartService.class);
    private final ProductService products = mock(ProductService.class);
    private final MockMvc mvc = mvc(new CartItemsController(cart, products, new CartMapper(), new ProductMapper(), new CreateCartItemValidator(),
            new PageValidator(), currentUser, new SessionCart()));

    private CartLine line(UUID productId, int quantity) {
        return new CartLine(Product.builder().id(productId).name("Zine").price(new BigDecimal("1000")).color("#89b2c4").build(), quantity);
    }

    @Test void listsAGuestCartPage() throws Exception {
        UUID productId = randomUUID();
        when(cart.page(any(Cart.class), isNull(), eq(1), eq(20))).thenReturn(List.of(line(productId, 2)));
        when(products.gallery(any(Product.class))).thenReturn(List.of());
        mvc.perform(get("/v1/cart-items")).andExpect(status().isOk()).andExpect(jsonPath("$[0].productId").value(productId.toString()))
                .andExpect(jsonPath("$[0].quantity").value(2)).andExpect(jsonPath("$[0].subtotal").value(2000));
    }

    @Test void listsTheCartOfTheSignedInUserAndRefusesABadPage() throws Exception {
        AppUser user = AppUser.builder().id(randomUUID()).build();
        signIn(user);
        when(cart.page(any(Cart.class), eq(user.id()), eq(2), eq(5))).thenReturn(List.of());
        mvc.perform(get("/v1/cart-items").param("page", "2").param("pageSize", "5").principal(principal)).andExpect(status().isOk());
        mvc.perform(get("/v1/cart-items").param("pageSize", "0")).andExpect(status().isBadRequest());
    }

    @Test void addsOneUnitOfAProduct() throws Exception {
        UUID productId = randomUUID();
        when(cart.add(any(Cart.class), isNull(), eq(productId))).thenReturn(line(productId, 1));
        when(products.gallery(any(Product.class))).thenReturn(List.of());
        mvc.perform(post("/v1/cart-items").contentType(MediaType.APPLICATION_JSON).content("{\\"productId\\":\\"" + productId + "\\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantity").value(1));
    }

    @Test void addRefusesAMissingProductIdAndAnUnknownProduct() throws Exception {
        UUID productId = randomUUID();
        mvc.perform(post("/v1/cart-items").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("productId is required."));
        mvc.perform(post("/v1/cart-items").contentType(MediaType.APPLICATION_JSON).content("not json")).andExpect(status().isBadRequest());
        when(cart.add(any(Cart.class), isNull(), eq(productId))).thenThrow(new NotFoundException("Product " + productId + " does not exist."));
        mvc.perform(post("/v1/cart-items").contentType(MediaType.APPLICATION_JSON).content("{\\"productId\\":\\"" + productId + "\\"}")).andExpect(status().isNotFound());
    }

    @Test void removesAProductAndReturnsTheRemovedItem() throws Exception {
        UUID productId = randomUUID(), absent = randomUUID();
        when(cart.remove(any(Cart.class), isNull(), eq(productId))).thenReturn(Optional.of(line(productId, 3)));
        when(cart.remove(any(Cart.class), isNull(), eq(absent))).thenReturn(Optional.empty());
        when(products.gallery(any(Product.class))).thenReturn(List.of());
        mvc.perform(delete("/v1/cart-items/" + productId)).andExpect(status().isOk()).andExpect(jsonPath("$.quantity").value(3));
        mvc.perform(delete("/v1/cart-items/" + absent)).andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Product " + absent + " is not in the cart."));
    }
}

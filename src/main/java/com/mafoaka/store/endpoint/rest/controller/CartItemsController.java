package com.mafoaka.store.endpoint.rest.controller;

import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.SessionCart;
import com.mafoaka.store.endpoint.rest.mapper.CartMapper;
import com.mafoaka.store.endpoint.rest.mapper.ProductMapper;
import com.mafoaka.store.endpoint.rest.model.cart.CartItem;
import com.mafoaka.store.endpoint.rest.model.cart.CreateCartItem;
import com.mafoaka.store.endpoint.rest.validator.PageValidator;
import com.mafoaka.store.endpoint.rest.validator.cart.CreateCartItemValidator;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.cart.CartLine;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.cart.CartService;
import com.mafoaka.store.service.product.ProductService;
import jakarta.servlet.http.HttpSession;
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
@RequestMapping("/v1/cart-items")
public class CartItemsController {
    private final CartService cart;
    private final ProductService products;
    private final CartMapper cartMapper;
    private final ProductMapper productMapper;
    private final CreateCartItemValidator validator;
    private final PageValidator pageValidator;
    private final CurrentUser currentUser;
    private final SessionCart sessionCart;

    public CartItemsController(CartService cart, ProductService products, CartMapper cartMapper, ProductMapper productMapper,
                               CreateCartItemValidator validator, PageValidator pageValidator, CurrentUser currentUser, SessionCart sessionCart) {
        this.cart = cart; this.products = products; this.cartMapper = cartMapper; this.productMapper = productMapper;
        this.validator = validator; this.pageValidator = pageValidator; this.currentUser = currentUser; this.sessionCart = sessionCart;
    }

    private UUID userId(Principal principal) { return currentUser.find(principal).map(AppUser::id).orElse(null); }

    private CartItem toRest(CartLine line) {
        return cartMapper.toRest(line, productMapper.toRest(line.product(), products.gallery(line.product())));
    }

    @GetMapping
    public List<CartItem> listCartItems(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int pageSize, HttpSession session, Principal principal) {
        pageValidator.validate(page, pageSize);
        return cart.page(sessionCart.of(session), userId(principal), page, pageSize).stream().map(this::toRest).toList();
    }

    @PostMapping
    public CartItem createCartItem(@RequestBody(required = false) CreateCartItem item, HttpSession session, Principal principal) {
        validator.validate(item);
        return toRest(cart.add(sessionCart.of(session), userId(principal), item.productId()));
    }

    @DeleteMapping("/{productId}")
    public CartItem deleteCartItem(@PathVariable UUID productId, HttpSession session, Principal principal) {
        return toRest(cart.remove(sessionCart.of(session), userId(principal), productId)
                .orElseThrow(() -> new NotFoundException("Product " + productId + " is not in the cart.")));
    }
}

package com.mafoaka.store.endpoint;

import com.mafoaka.store.model.cart.Cart;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;

/** The guest cart of an HTTP session. */
@Component
public class SessionCart {
    private static final String ATTRIBUTE = "cart";

    public Cart of(HttpSession session) {
        Cart cart = (Cart) session.getAttribute(ATTRIBUTE);
        if (cart == null) {
            cart = new Cart();
            session.setAttribute(ATTRIBUTE, cart);
        }
        return cart;
    }
}

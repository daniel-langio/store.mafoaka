package com.mafoaka.store;

import java.util.UUID;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

/** Guests: cart lives in the HTTP session. Logged-in users: cart lives in the DB; a guest cart is merged in on first access after login. */
@Service
public class CartService {
    private final CartItemRepo items;

    CartService(CartItemRepo items) { this.items = items; }

    private Cart session(HttpSession s) {
        Cart c = (Cart) s.getAttribute("cart");
        if (c == null) { c = new Cart(); s.setAttribute("cart", c); }
        return c;
    }

    private CartItem item(UUID uid, UUID pid) {
        return items.findByUserIdAndProductId(uid, pid).orElseGet(() -> new CartItem(uid, pid, 0));
    }

    private void merge(HttpSession s, AppUser u) {
        Cart c = (Cart) s.getAttribute("cart");
        if (c == null) return;
        c.getLines().forEach((pid, q) -> { CartItem i = item(u.getId(), pid); i.qty += q; items.save(i); });
        s.removeAttribute("cart");
    }

    @Transactional
    public Map<UUID, Integer> lines(HttpSession s, AppUser u) {
        if (u == null) return session(s).getLines();
        merge(s, u);
        Map<UUID, Integer> m = new LinkedHashMap<>();
        items.findByUserId(u.getId()).forEach(i -> m.put(i.productId, i.qty));
        return m;
    }

    @Transactional
    public void add(HttpSession s, AppUser u, UUID pid) {
        if (u == null) { session(s).add(pid); return; }
        merge(s, u);
        CartItem i = item(u.getId(), pid); // ponytail: concurrent double-add can hit the unique key, retry if it matters
        i.qty++;
        items.save(i);
    }

    @Transactional
    public void remove(HttpSession s, AppUser u, UUID pid) {
        if (u == null) session(s).remove(pid); else items.drop(u.getId(), pid);
    }

    @Transactional
    public void clear(HttpSession s, AppUser u) {
        s.removeAttribute("cart");
        if (u != null) items.clear(u.getId());
    }
}

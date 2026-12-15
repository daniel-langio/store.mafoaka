package com.mafoaka.store.service.cart;

import com.mafoaka.store.model.cart.Cart;
import com.mafoaka.store.model.cart.CartItem;
import com.mafoaka.store.model.cart.CartLine;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.repository.CartItemRepository;
import com.mafoaka.store.repository.ProductRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Guests: the cart lives in the session. Signed-in users: it lives in the database, and a guest cart is merged in on first access. */
@Service
public class CartService {
    private final CartItemRepository items;
    private final ProductRepository products;

    CartService(CartItemRepository items, ProductRepository products) { this.items = items; this.products = products; }

    private CartItem item(UUID userId, UUID productId) {
        return items.findByUserIdAndProductId(userId, productId).orElseGet(() -> CartItem.builder().userId(userId).productId(productId).qty(0).build());
    }

    private void merge(Cart guest, UUID userId) {
        guest.quantityByProductId().forEach((productId, quantity) -> {
            CartItem current = item(userId, productId);
            items.save(current.toBuilder().qty(current.qty() + quantity).build());
        });
        guest.clear();
    }

    private Map<UUID, Integer> quantityByProductId(Cart guest, UUID userId) {
        if (userId == null) return guest.quantityByProductId();
        merge(guest, userId);
        Map<UUID, Integer> quantityByProductId = new LinkedHashMap<>();
        items.findByUserId(userId).forEach(i -> quantityByProductId.put(i.productId(), i.qty()));
        return quantityByProductId;
    }

    @Transactional
    public List<CartLine> lines(Cart guest, UUID userId) {
        return quantityByProductId(guest, userId).entrySet().stream()
                .flatMap(e -> products.findById(e.getKey()).filter(Product::listed).stream().map(p -> new CartLine(p, e.getValue()))).toList();
    }

    /** A page of the lines; page starts at 1. ponytail: pages slice the whole cart, fine for a cart that holds a few lines. */
    @Transactional
    public List<CartLine> page(Cart guest, UUID userId, int page, int pageSize) {
        return lines(guest, userId).stream().skip((long) (page - 1) * pageSize).limit(pageSize).toList();
    }

    @Transactional
    public int count(Cart guest, UUID userId) {
        return quantityByProductId(guest, userId).values().stream().mapToInt(Integer::intValue).sum();
    }

    @Transactional
    public CartLine add(Cart guest, UUID userId, UUID productId) {
        Product product = products.findById(productId).filter(Product::listed).orElseThrow(() -> new NotFoundException("Product " + productId + " does not exist."));
        if (userId == null) {
            guest.add(productId, 1);
            return new CartLine(product, guest.quantityByProductId().get(productId));
        }
        merge(guest, userId);
        CartItem current = item(userId, productId); // ponytail: a concurrent double add can hit the unique key, retry if it matters
        return new CartLine(product, items.save(current.toBuilder().qty(current.qty() + 1).build()).qty());
    }

    /** The removed line, empty when the product was not in the cart. */
    @Transactional
    public Optional<CartLine> remove(Cart guest, UUID userId, UUID productId) {
        Optional<CartLine> line = lines(guest, userId).stream().filter(l -> l.product().id().equals(productId)).findFirst();
        if (userId == null) guest.remove(productId); else items.deleteByUserIdAndProductId(userId, productId);
        return line;
    }

    @Transactional
    public void clear(Cart guest, UUID userId) {
        guest.clear();
        if (userId != null) items.deleteByUserId(userId);
    }
}

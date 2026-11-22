package com.mafoaka.store;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Controller
class ShopController {
    private final ProductRepo products;
    private final OrderRepo orders;
    private final FavoriteRepo favorites;
    private final Accounts accounts;
    private final CartService cart;
    private final Layout layout;

    ShopController(ProductRepo products, OrderRepo orders, FavoriteRepo favorites, Accounts accounts, CartService cart, Layout layout) {
        this.products = products; this.orders = orders; this.favorites = favorites; this.accounts = accounts; this.cart = cart; this.layout = layout;
    }

    public record Line(Product product, int qty) { public BigDecimal subtotal() { return product.getPrice().multiply(BigDecimal.valueOf(qty)); } }

    private void cartModel(Model m, HttpSession s, AppUser me) {
        List<Line> lines = cart.lines(s, me).entrySet().stream()
                .flatMap(e -> products.findById(e.getKey()).stream().map(p -> new Line(p, e.getValue()))).toList();
        m.addAttribute("me", me);
        m.addAttribute("lines", lines);
        m.addAttribute("total", lines.stream().map(Line::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add));
        m.addAttribute("cartCount", lines.stream().mapToInt(Line::qty).sum());
    }

    private List<Product> filtered(String category) {
        if (category == null || category.isBlank()) return products.findAll();
        // the "Digital" filter means the digital flag, whatever category the seller typed
        if (category.equalsIgnoreCase("digital")) return products.findByDigitalTrue();
        return products.findByCategoryIgnoreCase(category);
    }

    private Set<Long> favIds(AppUser me) {
        return me == null ? Set.of() : favorites.findByUserId(me.getId()).stream().map(f -> f.productId).collect(Collectors.toSet());
    }

    @GetMapping("/")
    String home(@RequestParam(required = false) String category, Model m, HttpSession s, Principal p) {
        AppUser me = layout.fill(m, s, p);
        m.addAttribute("products", filtered(category));
        m.addAttribute("favIds", favIds(me));
        SiteSettings site = (SiteSettings) m.getAttribute("site");
        if (site.isHeroProduct() && site.getHeroProductId() != null) products.findById(site.getHeroProductId()).ifPresent(h -> m.addAttribute("heroProduct", h));
        m.addAttribute("ajaxNav", true);
        return "index";
    }

    /** htmx: swap only the product grid when filtering. */
    @GetMapping(value = "/products", headers = "HX-Request")
    String grid(@RequestParam(required = false) String category, Model m, Principal p) {
        m.addAttribute("products", filtered(category));
        m.addAttribute("favIds", favIds(accounts.current(p)));
        return "fragments :: grid(items=${products})";
    }

    @PostMapping("/cart/add/{id}")
    String add(@PathVariable Long id, HttpSession s, Principal p, Model m) {
        AppUser me = accounts.current(p);
        if (products.existsById(id)) cart.add(s, me, id);
        cartModel(m, s, me);
        return "fragments :: cart";
    }

    @PostMapping("/cart/remove/{id}")
    String remove(@PathVariable Long id, HttpSession s, Principal p, Model m) {
        AppUser me = accounts.current(p);
        cart.remove(s, me, id);
        cartModel(m, s, me);
        return "fragments :: cart";
    }

    @GetMapping("/cart")
    String cartFragment(HttpSession s, Principal p, Model m) {
        cartModel(m, s, accounts.current(p));
        return "fragments :: cart";
    }

    @PostMapping("/checkout")
    String checkout(@RequestParam String name, @RequestParam String email, HttpSession s, Principal p, Model m) {
        AppUser me = accounts.current(p);
        cartModel(m, s, me);
        BigDecimal total = (BigDecimal) m.getAttribute("total");
        if (((List<?>) m.getAttribute("lines")).isEmpty() || name.isBlank() || !email.matches("^[^@\\s]+@[^@\\s]+$")) {
            m.addAttribute("error", "Add items and enter a valid name and email.");
            return "fragments :: cart";
        }
        OrderRecord o = orders.save(new OrderRecord(me == null ? null : me.getId(), name.trim(), email.trim(), total));
        cart.clear(s, me);
        m.addAttribute("orderId", o.getId());
        m.addAttribute("cartCount", 0);
        return "fragments :: confirmation";
    }
}

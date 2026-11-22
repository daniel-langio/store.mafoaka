package com.mafoaka.store;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@Controller
class ShopController {
    private final ProductRepo products;
    private final OrderRepo orders;
    private final FeaturedFilterRepo filters;

    ShopController(ProductRepo products, OrderRepo orders, FeaturedFilterRepo filters) { this.products = products; this.orders = orders; this.filters = filters; }

    private Cart cart(HttpSession s) {
        Cart c = (Cart) s.getAttribute("cart");
        if (c == null) { c = new Cart(); s.setAttribute("cart", c); }
        return c;
    }

    public record Line(Product product, int qty) { public BigDecimal subtotal() { return product.getPrice().multiply(BigDecimal.valueOf(qty)); } }

    private void cartModel(Model m, Cart c) {
        List<Line> lines = c.getLines().entrySet().stream()
                .flatMap(e -> products.findById(e.getKey()).stream().map(p -> new Line(p, e.getValue()))).toList();
        m.addAttribute("lines", lines);
        m.addAttribute("total", lines.stream().map(Line::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add));
        m.addAttribute("cartCount", c.count());
    }

    @GetMapping("/")
    String home(@RequestParam(required = false) String category, Model m, HttpSession s) {
        m.addAttribute("products", category == null || category.isBlank() ? products.findAll() : products.findByCategoryIgnoreCase(category));
        m.addAttribute("category", category);
        m.addAttribute("featuredFilters", filters.findAllByOrderByPositionAsc());
        m.addAttribute("cartCount", cart(s).count());
        return "index";
    }

    /** htmx: swap only the product grid when filtering. */
    @GetMapping(value = "/products", headers = "HX-Request")
    String grid(@RequestParam(required = false) String category, Model m) {
        m.addAttribute("products", category == null || category.isBlank() ? products.findAll() : products.findByCategoryIgnoreCase(category));
        return "fragments :: grid";
    }

    @PostMapping("/cart/add/{id}")
    String add(@PathVariable Long id, HttpSession s, Model m) {
        if (products.existsById(id)) cart(s).add(id);
        cartModel(m, cart(s));
        return "fragments :: cart";
    }

    @PostMapping("/cart/remove/{id}")
    String remove(@PathVariable Long id, HttpSession s, Model m) {
        cart(s).remove(id);
        cartModel(m, cart(s));
        return "fragments :: cart";
    }

    @GetMapping("/cart")
    String cartFragment(HttpSession s, Model m) {
        cartModel(m, cart(s));
        return "fragments :: cart";
    }

    @PostMapping("/checkout")
    String checkout(@RequestParam String name, @RequestParam String email, HttpSession s, Model m) {
        Cart c = cart(s);
        cartModel(m, c);
        @SuppressWarnings("unchecked") BigDecimal total = (BigDecimal) m.getAttribute("total");
        if (c.count() == 0 || name.isBlank() || !email.matches("^[^@\\s]+@[^@\\s]+$")) {
            m.addAttribute("error", "Add items and enter a valid name and email.");
            return "fragments :: cart";
        }
        OrderRecord o = orders.save(new OrderRecord(name.trim(), email.trim(), total));
        s.removeAttribute("cart");
        m.addAttribute("orderId", o.getId());
        m.addAttribute("cartCount", 0);
        return "fragments :: confirmation";
    }
}

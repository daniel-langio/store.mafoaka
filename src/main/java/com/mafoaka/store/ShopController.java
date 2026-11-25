package com.mafoaka.store;

import tools.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import java.util.UUID;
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
    private final Papi papi;
    private final DownloadRepo downloads;
    private final String baseUrl;
    private final FavoriteRepo favorites;
    private final Accounts accounts;
    private final CartService cart;
    private final Layout layout;
    private final UserRepo users;
    private final ProductImageRepo productImages;

    ShopController(DownloadRepo downloads, Papi papi, @Value("${app.base-url}") String baseUrl, ProductRepo products, OrderRepo orders, FavoriteRepo favorites, Accounts accounts, CartService cart, Layout layout, UserRepo users, ProductImageRepo productImages) {
        this.downloads = downloads; this.papi = papi; this.baseUrl = baseUrl; this.productImages = productImages; this.users = users; this.products = products; this.orders = orders; this.favorites = favorites; this.accounts = accounts; this.cart = cart; this.layout = layout;
    }

    private static String token() { byte[] b = new byte[32]; new java.security.SecureRandom().nextBytes(b); return java.util.HexFormat.of().formatHex(b); }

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

    private Set<UUID> favIds(AppUser me) {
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

    @GetMapping("/products/{id}")
    String detail(@PathVariable UUID id, Model m, HttpSession s, Principal p) {
        Product prod = products.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        AppUser me = layout.fill(m, s, p);
        // similar: same category first, topped up with other products
        List<Product> similar = new java.util.ArrayList<>(products.findByCategoryIgnoreCase(prod.getCategory()));
        similar.removeIf(o -> o.getId().equals(id));
        if (similar.size() < 4) products.findAll().stream()
                .filter(o -> !o.getId().equals(id) && similar.stream().noneMatch(x -> x.getId().equals(o.getId())))
                .limit(4 - similar.size()).forEach(similar::add);
        List<ProductImage> gallery = productImages.findByProductIdOrderByPositionAsc(id);
        if (gallery.isEmpty() && prod.getImageKey() != null) gallery = List.of(new ProductImage(id, prod.getImageKey(), 0)); // photo saved before galleries existed
        m.addAttribute("images", gallery);
        m.addAttribute("product", prod);
        m.addAttribute("seller", prod.getOwnerId() == null ? null : users.findById(prod.getOwnerId()).orElse(null));
        m.addAttribute("similar", similar.subList(0, Math.min(4, similar.size())));
        m.addAttribute("favIds", favIds(me));
        return "product";
    }

    /** htmx: swap only the product grid when filtering. */
    @GetMapping(value = "/products", headers = "HX-Request")
    String grid(@RequestParam(required = false) String category, Model m, Principal p) {
        m.addAttribute("products", filtered(category));
        m.addAttribute("favIds", favIds(accounts.current(p)));
        return "fragments :: grid(items=${products})";
    }

    @PostMapping("/cart/add/{id}")
    String add(@PathVariable UUID id, HttpSession s, Principal p, Model m) {
        AppUser me = accounts.current(p);
        if (products.existsById(id)) cart.add(s, me, id);
        cartModel(m, s, me);
        return "fragments :: cart";
    }

    @PostMapping("/cart/remove/{id}")
    String remove(@PathVariable UUID id, HttpSession s, Principal p, Model m) {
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
    String checkout(@RequestParam String name, @RequestParam String email, HttpSession s, Principal p, Model m, HttpServletResponse res) {
        AppUser me = accounts.current(p);
        cartModel(m, s, me);
        BigDecimal total = (BigDecimal) m.getAttribute("total");
        if (((List<?>) m.getAttribute("lines")).isEmpty() || name.isBlank() || !email.matches("^[^@\\s]+@[^@\\s]+$")) {
            m.addAttribute("error", "Add items and enter a valid name and email.");
            return "fragments :: cart";
        }
        long mga = total.setScale(0, java.math.RoundingMode.HALF_UP).longValue(); // prices are in Ariary
        if (!papi.enabled() || mga < 300) {
            m.addAttribute("error", papi.enabled() ? "Minimum order is 300 Ar." : "Payments are not configured.");
            return "fragments :: cart";
        }
        OrderRecord o = orders.save(new OrderRecord(me == null ? null : me.getId(), name.trim(), email.trim(), total));
        o.delivery = ((List<Line>) m.getAttribute("lines")).stream().filter(l -> l.product().isDigital() && l.product().delivery != null)
                .map(l -> l.product().getName() + ":\n" + l.product().delivery).collect(java.util.stream.Collectors.joining("\n\n"));
        try {
            JsonNode link = papi.createLink(o.getId().toString(), mga, o.customerName, "MAFOAKA order " + o.getId(), baseUrl);
            o.amountMga = mga; o.notificationToken = link.path("notificationToken").asString(); o.payUrl = link.path("paymentLink").asString();
            orders.save(o);
            ((List<Line>) m.getAttribute("lines")).stream().filter(l -> l.product().fileKey != null).forEach(l -> downloads.save(
                    new Download(token(), o.getId(), l.product().getName(), l.product().fileKey, l.product().fileName)));
        } catch (RuntimeException e) {
            o.status = "FAILED"; orders.save(o);
            m.addAttribute("error", "Could not start the payment. Please try again.");
            return "fragments :: cart";
        }
        cart.clear(s, me);
        res.setHeader("HX-Redirect", o.payUrl); // htmx: navigate to Papi's hosted page
        return "fragments :: cart";
    }
}

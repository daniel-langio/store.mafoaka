package com.mafoaka.store.endpoint.web;

import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import java.net.URI;
import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.SessionCart;
import com.mafoaka.store.endpoint.rest.model.order.CreateOrder;
import com.mafoaka.store.endpoint.rest.validator.order.CreateOrderValidator;
import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.cart.CartLine;
import com.mafoaka.store.model.order.OrderRecord;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.site.SiteSettings;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.FavoriteService;
import com.mafoaka.store.service.cart.CartService;
import com.mafoaka.store.service.order.OrderService;
import com.mafoaka.store.service.product.ProductService;
import com.mafoaka.store.service.user.UserService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class ShopController {
    private final ProductService products;
    private final CartService cart;
    private final OrderService orders;
    private final FavoriteService favorites;
    private final UserService users;
    private final CurrentUser currentUser;
    private final SessionCart sessionCart;
    private final CreateOrderValidator orderValidator;
    private final Layout layout;
    private final Paths paths;

    ShopController(ProductService products, CartService cart, OrderService orders, FavoriteService favorites, UserService users,
                   CurrentUser currentUser, SessionCart sessionCart, CreateOrderValidator orderValidator, Layout layout, Paths paths) {
        this.products = products; this.cart = cart; this.orders = orders; this.favorites = favorites; this.users = users;
        this.currentUser = currentUser; this.sessionCart = sessionCart; this.orderValidator = orderValidator; this.layout = layout; this.paths = paths;
    }

    private UUID idOf(AppUser user) { return user == null ? null : user.id(); }

    private void cartModel(Model m, HttpSession s, AppUser me) {
        List<CartLine> lines = cart.lines(sessionCart.of(s), idOf(me));
        m.addAttribute("me", me);
        m.addAttribute("lines", lines);
        m.addAttribute("total", lines.stream().map(CartLine::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add));
        m.addAttribute("cartCount", lines.stream().mapToInt(CartLine::quantity).sum());
    }

    private Set<UUID> favoriteIds(AppUser me) { return me == null ? Set.of() : favorites.productIds(me.id()); }

    @GetMapping("/")
    String home(@RequestParam(required = false) String category, Model m, HttpSession s, Principal p) {
        AppUser me = layout.fill(m, s, p);
        m.addAttribute("products", products.list(category));
        m.addAttribute("favIds", favoriteIds(me));
        SiteSettings site = (SiteSettings) m.getAttribute("site");
        if (site.heroProduct() && site.heroProductId() != null) products.findById(site.heroProductId()).filter(Product::listed).ifPresent(h -> m.addAttribute("heroProduct", h));
        m.addAttribute("ajaxNav", true);
        if (category != null && !category.isBlank()) m.addAttribute("currentCategory", category);
        return "index";
    }

    /** The product pages moved to /u/{handle}/{slug}: the old links answer 301. */
    @GetMapping("/products/{id}")
    ResponseEntity<Void> movedProduct(@PathVariable UUID id) {
        return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY).location(URI.create(paths.product(products.get(id)))).build();
    }

    @GetMapping("/u/{handle}/{slug}")
    String detail(@PathVariable String handle, @PathVariable String slug, Model m, HttpSession s, Principal p) {
        AppUser me = layout.fill(m, s, p);
        AppUser seller = users.findByHandle(handle).orElseThrow(() -> new NotFoundException("User " + handle + " does not exist."));
        Product product = products.getBySlug(seller.id(), slug, me);
        m.addAttribute("images", products.gallery(product));
        m.addAttribute("product", product);
        m.addAttribute("seller", seller);
        m.addAttribute("canonical", paths.absolute(paths.product(product)));
        m.addAttribute("similar", products.similar(product));
        m.addAttribute("favIds", favoriteIds(me));
        m.addAttribute("canEdit", me != null && (me.admin() || me.id().equals(product.ownerId())));
        return "product";
    }

    /** htmx: swaps only the product grid when filtering. */
    @GetMapping(value = "/products", headers = "HX-Request")
    String grid(@RequestParam(required = false) String category, Model m, Principal p) {
        m.addAttribute("products", products.list(category));
        m.addAttribute("favIds", favoriteIds(currentUser.find(p).orElse(null)));
        return "fragments :: grid(items=${products})";
    }

    @PostMapping("/cart/add/{id}")
    String add(@PathVariable UUID id, HttpSession s, Principal p, Model m) {
        AppUser me = currentUser.find(p).orElse(null);
        try { cart.add(sessionCart.of(s), idOf(me), id); }
        catch (NotFoundException ignored) { /* a product deleted meanwhile is not added */ }
        cartModel(m, s, me);
        return "fragments :: cart";
    }

    @PostMapping("/cart/remove/{id}")
    String remove(@PathVariable UUID id, HttpSession s, Principal p, Model m) {
        AppUser me = currentUser.find(p).orElse(null);
        cart.remove(sessionCart.of(s), idOf(me), id);
        cartModel(m, s, me);
        return "fragments :: cart";
    }

    @GetMapping("/cart")
    String cartFragment(HttpSession s, Principal p, Model m) {
        cartModel(m, s, currentUser.find(p).orElse(null));
        return "fragments :: cart";
    }

    @PostMapping("/checkout")
    String checkout(@RequestParam String name, @RequestParam String email, HttpSession s, Principal p, Model m, HttpServletResponse res) {
        AppUser me = currentUser.find(p).orElse(null);
        cartModel(m, s, me);
        try {
            orderValidator.validate(new CreateOrder(name, email));
            OrderRecord order = orders.checkout(sessionCart.of(s), idOf(me), name, email);
            res.setHeader("HX-Redirect", order.payUrl()); // htmx navigates to Papi's hosted page
        } catch (BadRequestException | BadGatewayException e) {
            m.addAttribute("error", e.getMessage());
        }
        return "fragments :: cart";
    }
}

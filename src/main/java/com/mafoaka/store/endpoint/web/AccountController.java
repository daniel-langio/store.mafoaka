package com.mafoaka.store.endpoint.web;

import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.rest.mapper.ProductMapper;
import com.mafoaka.store.endpoint.rest.model.product.CreateProduct;
import com.mafoaka.store.endpoint.rest.validator.product.CreateProductValidator;
import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.FavoriteService;
import com.mafoaka.store.service.product.ProductService;
import com.mafoaka.store.service.user.UserService;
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
import org.springframework.web.multipart.MultipartFile;

/** Profile, favorites, publishing and deleting products. */
@Controller
class AccountController {
    private final ProductService products;
    private final UserService users;
    private final FavoriteService favorites;
    private final CurrentUser currentUser;
    private final CreateProductValidator validator;
    private final ProductMapper mapper;
    private final Layout layout;

    AccountController(ProductService products, UserService users, FavoriteService favorites, CurrentUser currentUser,
                      CreateProductValidator validator, ProductMapper mapper, Layout layout) {
        this.products = products; this.users = users; this.favorites = favorites; this.currentUser = currentUser;
        this.validator = validator; this.mapper = mapper; this.layout = layout;
    }

    private String profilePage(AppUser owner, AppUser me, Model m) {
        Set<UUID> favoriteIds = me == null ? Set.of() : favorites.productIds(me.id());
        boolean own = me != null && me.id().equals(owner.id());
        m.addAttribute("owner", owner);
        m.addAttribute("items", products.findByOwnerId(owner.id()));
        m.addAttribute("mine", own);
        m.addAttribute("favIds", favoriteIds);
        m.addAttribute("favorites", own ? products.findAllById(favoriteIds) : List.of());
        m.addAttribute("showDelete", true);
        return "profile";
    }

    @GetMapping("/profile")
    String profile(Model m, HttpSession s, Principal p) {
        AppUser me = layout.fill(m, s, p);
        return profilePage(me, me, m);
    }

    @GetMapping("/users/{id}")
    String user(@PathVariable UUID id, Model m, HttpSession s, Principal p) {
        AppUser me = layout.fill(m, s, p);
        return profilePage(users.findById(id).orElseThrow(() -> new NotFoundException("User " + id + " does not exist.")), me, m);
    }

    @PostMapping("/favorites/{id}")
    String toggleFavorite(@PathVariable UUID id, Principal p, Model m) {
        Product product = products.get(id);
        AppUser me = currentUser.require(p);
        m.addAttribute("prod", product);
        m.addAttribute("isFav", favorites.toggle(me.id(), id));
        return "fragments :: heart(prod=${prod},isFav=${isFav})";
    }

    @GetMapping("/products/new")
    String sellForm(Model m, HttpSession s, Principal p) {
        layout.fill(m, s, p);
        m.addAttribute("colors", validator.colors());
        return "sell";
    }

    @PostMapping("/products")
    String publish(@RequestParam String name, @RequestParam String category, @RequestParam BigDecimal price,
                   @RequestParam(defaultValue = "") String delivery, @RequestParam(required = false) MultipartFile file, @RequestParam String color,
                   @RequestParam(defaultValue = "") String description, @RequestParam(required = false) List<MultipartFile> photos,
                   Model m, HttpSession s, Principal p) {
        AppUser me = layout.fill(m, s, p);
        CreateProduct request = new CreateProduct(name, category, price, color, description, delivery, file, photos);
        try {
            validator.validate(request);
            return "redirect:/products/" + products.publish(mapper.toDomain(request, me.id())).id();
        } catch (BadRequestException | BadGatewayException e) {
            m.addAttribute("error", e.getMessage());
            m.addAttribute("colors", validator.colors());
            m.addAttribute("name", name.trim()); m.addAttribute("category", category.trim()); m.addAttribute("price", price);
            m.addAttribute("delivery", delivery.trim()); m.addAttribute("description", description.trim());
            return "sell";
        }
    }

    @PostMapping("/products/{id}/delete")
    String delete(@PathVariable UUID id, Principal p) {
        products.delete(id, currentUser.require(p));
        return "redirect:/profile";
    }
}

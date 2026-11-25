package com.mafoaka.store;

import java.util.UUID;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Profile, favorites, publishing and deleting products. */
@Controller
class AccountController {
    static final List<String> COLORS = List.of("#89b2c4", "#8cbfb5", "#ded9cb", "#e1d1d2", "#de6137", "#284c60", "#af272f", "#24292a");

    private final ProductRepo products;
    private final UserRepo users;
    private final FavoriteRepo favorites;
    private final CartItemRepo cartItems;
    private final Accounts accounts;
    private final Layout layout;
    private final ImageStore images;
    private final FileStore fileStore;
    private final ProductImageRepo productImages;
    static final int MAX_PHOTOS = 6;

    AccountController(ProductRepo products, UserRepo users, FavoriteRepo favorites, CartItemRepo cartItems, Accounts accounts, Layout layout, ImageStore images, FileStore fileStore, ProductImageRepo productImages) {
        this.fileStore = fileStore;
        this.productImages = productImages; this.images = images; this.products = products; this.users = users; this.favorites = favorites; this.cartItems = cartItems; this.accounts = accounts; this.layout = layout;
    }

    private static ResponseStatusException status(HttpStatus s) { return new ResponseStatusException(s); }

    private String profilePage(AppUser owner, AppUser me, Model m) {
        List<Product> mine = products.findByOwnerIdOrderByIdDesc(owner.getId());
        Set<UUID> favIds = me == null ? Set.of() : favorites.findByUserId(me.getId()).stream().map(f -> f.productId).collect(Collectors.toSet());
        boolean own = me != null && me.getId().equals(owner.getId());
        m.addAttribute("owner", owner);
        m.addAttribute("items", mine);
        m.addAttribute("mine", own);
        m.addAttribute("favIds", favIds);
        m.addAttribute("favorites", own ? products.findAllById(favIds) : List.of());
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
        return profilePage(users.findById(id).orElseThrow(() -> status(HttpStatus.NOT_FOUND)), me, m);
    }

    @PostMapping("/favorites/{id}")
    String toggleFavorite(@PathVariable UUID id, Principal p, Model m) {
        AppUser me = accounts.current(p);
        Product prod = products.findById(id).orElseThrow(() -> status(HttpStatus.NOT_FOUND));
        if (me == null) throw status(HttpStatus.UNAUTHORIZED);
        var existing = favorites.findByUserIdAndProductId(me.getId(), id);
        existing.ifPresentOrElse(favorites::delete, () -> favorites.save(new Favorite(me.getId(), id)));
        m.addAttribute("prod", prod);
        m.addAttribute("isFav", existing.isEmpty());
        return "fragments :: heart(prod=${prod},isFav=${isFav})";
    }

    @GetMapping("/products/new")
    String sellForm(Model m, HttpSession s, Principal p) {
        layout.fill(m, s, p);
        m.addAttribute("colors", COLORS);
        return "sell";
    }

    @PostMapping("/products")
    String publish(@RequestParam String name, @RequestParam String category, @RequestParam BigDecimal price,
                   @RequestParam(defaultValue = "") String delivery, @RequestParam(required = false) org.springframework.web.multipart.MultipartFile file, @RequestParam String color,
                   @RequestParam(defaultValue = "") String description, @RequestParam(required = false) List<org.springframework.web.multipart.MultipartFile> photos,
                   Model m, HttpSession s, Principal p) {
        AppUser me = layout.fill(m, s, p);
        name = name.trim(); category = category.trim(); delivery = delivery.trim(); description = description.trim();
        String error = null;
        if (name.isEmpty() || name.length() > 120) error = "Name must be 1-120 characters.";
        else if (category.isEmpty() || category.length() > 40) error = "Category must be 1-40 characters.";
        else if (price.signum() <= 0 || price.compareTo(new BigDecimal("300")) < 0 || price.compareTo(new BigDecimal("100000000")) > 0) error = "Price must be between 300 and 100 000 000 Ar.";
        else if (delivery.length() > 2000) error = "The message to the buyer is limited to 2000 characters.";
        else if (description.length() > 2000) error = "Description is limited to 2000 characters.";
        else if (!COLORS.contains(color)) error = "Pick one of the colors.";
        List<org.springframework.web.multipart.MultipartFile> files = photos == null ? List.of() : photos.stream().filter(f -> !f.isEmpty()).toList();
        List<String> keys = new java.util.ArrayList<>();
        if (error == null && files.size() > MAX_PHOTOS) error = "You can add up to " + MAX_PHOTOS + " photos.";
        if (error == null) {
            try { for (var f : files) keys.add(images.save(f)); }
            catch (IllegalArgumentException e) { error = e.getMessage(); keys.forEach(images::delete); keys.clear(); }
        }
        String fileKey = null;
        if (error == null) {
            try { fileKey = fileStore.save(file); } catch (IllegalArgumentException e) { error = e.getMessage(); keys.forEach(images::delete); }
        }
        if (error != null) {
            m.addAttribute("error", error);
            m.addAttribute("colors", COLORS);
            m.addAttribute("name", name); m.addAttribute("category", category); m.addAttribute("price", price); m.addAttribute("delivery", delivery); m.addAttribute("description", description);
            return "sell";
        }
        Product created = new Product(name, category, true, color, price.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString(), me.getId());
        created.delivery = delivery.isEmpty() ? null : delivery;
        created.fileKey = fileKey;
        created.fileName = java.util.Objects.requireNonNullElse(file.getOriginalFilename(), "file").replaceAll(".*[/\\\\]", "").replaceAll("[^\\w.\\- ]", "_");
        if (created.fileName.length() > 120) created.fileName = created.fileName.substring(created.fileName.length() - 120);
        created.description = description.isEmpty() ? null : description;
        created.imageKey = keys.isEmpty() ? null : keys.get(0);
        Product saved = products.save(created);
        for (int i = 0; i < keys.size(); i++) productImages.save(new ProductImage(saved.getId(), keys.get(i), i));
        return "redirect:/products/" + saved.getId();
    }

    @PostMapping("/products/{id}/delete")
    String delete(@PathVariable UUID id, Principal p) {
        AppUser me = accounts.current(p);
        Product prod = products.findById(id).orElseThrow(() -> status(HttpStatus.NOT_FOUND));
        if (me == null || !(me.isAdmin() || me.getId().equals(prod.getOwnerId()))) throw status(HttpStatus.FORBIDDEN);
        cartItems.purgeProduct(id);
        favorites.purgeProduct(id);
        products.delete(prod);
        productImages.findByProductIdOrderByPositionAsc(id).forEach(i -> images.delete(i.getImageKey()));
        if (prod.getImageKey() != null) images.delete(prod.getImageKey()); // no-op if already removed above
        productImages.purgeProduct(id);
        return "redirect:/profile";
    }
}

package com.mafoaka.store.endpoint.web;

import com.mafoaka.store.service.video.VideoResolver;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.rest.mapper.ProductActionMapper;
import com.mafoaka.store.endpoint.rest.mapper.ProductMapper;
import com.mafoaka.store.endpoint.rest.model.product.CreateProductActions;
import com.mafoaka.store.endpoint.rest.validator.product.ProductActionsValidator;
import com.mafoaka.store.endpoint.rest.validator.product.UpdateProductValidator;
import com.mafoaka.store.endpoint.rest.model.product.UpdateProduct;
import com.mafoaka.store.model.product.ProductActionResult;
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
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;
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
    private final ProductActionsValidator actionsValidator;
    private final ProductActionMapper actionMapper;
    private final UpdateProductValidator updateValidator;
    private final Layout layout;
    private final Paths paths;
    private final VideoResolver videos;

    AccountController(ProductService products, UserService users, FavoriteService favorites, CurrentUser currentUser,
                      CreateProductValidator validator, ProductMapper mapper, ProductActionsValidator actionsValidator, ProductActionMapper actionMapper,
                      UpdateProductValidator updateValidator, Layout layout, Paths paths, VideoResolver videos) {
        this.products = products; this.users = users; this.favorites = favorites; this.currentUser = currentUser;
        this.validator = validator; this.mapper = mapper; this.actionsValidator = actionsValidator; this.actionMapper = actionMapper;
        this.updateValidator = updateValidator; this.layout = layout; this.paths = paths; this.videos = videos;
    }

    private static final String PRODUCT_GRID = "fragments :: userGrid(items=${items},oob=true)";

    private boolean productsModel(AppUser owner, AppUser me, String userPath, String q, Model m) {
        Set<UUID> favoriteIds = me == null ? Set.of() : favorites.productIds(me.id());
        m.addAttribute("me", me);
        m.addAttribute("owner", owner);
        m.addAttribute("userPath", userPath);
        m.addAttribute("tab", "products");
        m.addAttribute("noun", "product");
        String text = q == null ? "" : q.trim();
        m.addAttribute("q", text);
        m.addAttribute("items", products.findByOwnerId(owner.id(), text, me));
        boolean own = me != null && me.id().equals(owner.id());
        m.addAttribute("mine", own);
        m.addAttribute("favIds", favoriteIds);
        m.addAttribute("archiveDays", products.archiveDays());
        m.addAttribute("manage", me != null && (me.admin() || me.id().equals(owner.id())));
        return own;
    }

    private static final String PANEL_SWAP = "fragments :: userPanelSwap";

    private void favoritesModel(boolean own, AppUser me, Model m) {
        m.addAttribute("favorites", own ? products.findAllById(favorites.productIds(me.id())) : List.of());
    }

    private String profilePage(AppUser owner, AppUser me, String userPath, String q, Model m) {
        boolean own = productsModel(owner, me, userPath, q, m);
        favoritesModel(own, me, m);
        return "profile";
    }

    private AppUser owner(UUID id) { return users.findById(id).orElseThrow(() -> new NotFoundException("User " + id + " does not exist.")); }

    private AppUser owner(String handle) { return users.findByHandle(handle).orElseThrow(() -> new NotFoundException("User " + handle + " does not exist.")); }

    /** The user pages moved to /u/{handle}: the old links answer 301 with their query. */
    @GetMapping("/users/{id}")
    ResponseEntity<Void> movedUser(@PathVariable UUID id, HttpServletRequest request) {
        String query = request.getQueryString();
        return ResponseEntity.status(HttpStatus.MOVED_PERMANENTLY).location(URI.create(paths.user(owner(id)) + (query == null ? "" : "?" + query))).build();
    }

    @GetMapping("/profile")
    String profile(@RequestParam(required = false) String q, Model m, HttpSession s, Principal p) {
        AppUser me = layout.fill(m, s, p);
        return profilePage(me, me, "/profile", q, m);
    }

    /** htmx: swaps only the product grid and its count while searching. */
    @GetMapping(value = "/profile", headers = {"HX-Request", "!HX-History-Restore-Request"})
    String profileGrid(@RequestParam(required = false) String q, Model m, Principal p) {
        AppUser me = currentUser.require(p);
        productsModel(me, me, "/profile", q, m);
        return PRODUCT_GRID;
    }

    /** htmx: a tab switch swaps the panel, the count and the search form. */
    @GetMapping(value = "/profile", headers = {"HX-Request", "!HX-History-Restore-Request", "HX-Target=panel"})
    String profilePanel(@RequestParam(required = false) String q, Model m, Principal p) {
        AppUser me = currentUser.require(p);
        favoritesModel(productsModel(me, me, "/profile", q, m), me, m);
        return PANEL_SWAP;
    }

    @GetMapping(value = "/u/{handle}", headers = {"HX-Request", "!HX-History-Restore-Request", "HX-Target=panel"})
    String userPanel(@PathVariable String handle, @RequestParam(required = false) String q, Model m, Principal p) {
        AppUser me = currentUser.find(p).orElse(null);
        AppUser owner = owner(handle);
        favoritesModel(productsModel(owner, me, paths.user(owner), q, m), me, m);
        return PANEL_SWAP;
    }

    @GetMapping("/u/{handle}")
    String user(@PathVariable String handle, @RequestParam(required = false) String q, Model m, HttpSession s, Principal p) {
        AppUser me = layout.fill(m, s, p);
        AppUser owner = owner(handle);
        m.addAttribute("canonical", paths.absolute(paths.user(owner)));
        return profilePage(owner, me, paths.user(owner), q, m);
    }

    /** htmx: swaps only the product grid and its count while searching. */
    @GetMapping(value = "/u/{handle}", headers = {"HX-Request", "!HX-History-Restore-Request"})
    String userGrid(@PathVariable String handle, @RequestParam(required = false) String q, Model m, Principal p) {
        AppUser owner = owner(handle);
        productsModel(owner, currentUser.find(p).orElse(null), paths.user(owner), q, m);
        return PRODUCT_GRID;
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
                   @RequestParam(defaultValue = "") String deliveryText, @RequestParam(required = false) MultipartFile file, @RequestParam String color,
                   @RequestParam(defaultValue = "") String description, @RequestParam(required = false) List<MultipartFile> photos,
                   @RequestParam(defaultValue = "") String sourceUrl, @RequestParam(defaultValue = "") String photoLinks, @RequestParam(required = false) Boolean digital,
                   @RequestParam(required = false) MultipartFile video, @RequestParam(defaultValue = "") String videoLink, Model m, HttpSession s, Principal p, HttpServletResponse response) {
        AppUser me = layout.fill(m, s, p);
        CreateProduct request = new CreateProduct(name, category, price, color, description, deliveryText, file, photos, sourceUrl, lines(photoLinks), digital, video, videoLink);
        try {
            validator.validate(request);
            return "redirect:" + paths.product(products.publish(mapper.toDomain(request, me.id())));
        } catch (BadRequestException | BadGatewayException e) {
            response.setStatus(e.status().value());
            m.addAttribute("error", e.getMessage());
            m.addAttribute("colors", validator.colors());
            m.addAttribute("name", name.trim()); m.addAttribute("category", category.trim()); m.addAttribute("price", price);
            m.addAttribute("deliveryText", deliveryText.trim()); m.addAttribute("description", description.trim()); m.addAttribute("sourceUrl", sourceUrl.trim()); m.addAttribute("photoLinks", photoLinks.trim()); m.addAttribute("digital", digital); m.addAttribute("videoLink", videoLink.trim());
            return "sell";
        }
    }

    /** Unlists, relists or deletes the checked products of a seller; htmx gets the refreshed grid, a plain form is sent back to the page. */
    @PostMapping("/products/actions")
    String actions(@RequestParam String action, @RequestParam(name = "ids", required = false) List<UUID> ids, @RequestParam UUID ownerId,
                   @RequestParam(required = false) String q, @RequestHeader(name = "HX-Request", required = false) String htmx, Model m, Principal p) {
        AppUser me = currentUser.require(p);
        CreateProductActions request = new CreateProductActions(action, ids == null ? List.of() : ids);
        actionsValidator.validate(request);
        String error = products.apply(actionMapper.toDomain(request), request.productIds(), me).stream().map(ProductActionResult::error).filter(Objects::nonNull).map(Throwable::getMessage).findFirst().orElse(null);
        String userPath = me.id().equals(ownerId) ? "/profile" : paths.user(ownerId);
        if (htmx == null) return "redirect:" + UriComponentsBuilder.fromPath(userPath).queryParamIfPresent("q", Optional.ofNullable(q).filter(text -> !text.isBlank())).build().encode().toUriString();
        productsModel(owner(ownerId), me, userPath, q, m);
        m.addAttribute("error", error);
        return PRODUCT_GRID;
    }

    private List<String> lines(String text) { return text.lines().map(String::trim).filter(line -> !line.isEmpty()).toList(); }

    @GetMapping("/products/{id}/edit")
    String editForm(@PathVariable UUID id, Model m, HttpSession s, Principal p) {
        layout.fill(m, s, p);
        Product product = products.getForChange(id, currentUser.require(p));
        editModel(product, m);
        editValues(product, m);
        return "product-edit";
    }

    private void editValues(Product product, Model m) {
        m.addAttribute("name", product.name()); m.addAttribute("category", product.category()); m.addAttribute("price", product.price());
        m.addAttribute("description", product.description()); m.addAttribute("sourceUrl", product.sourceUrl()); m.addAttribute("color", product.color());
    }

    private void editModel(Product product, Model m) {
        m.addAttribute("product", product);
        m.addAttribute("images", products.gallery(product));
        m.addAttribute("video", videos.of(product).orElse(null));
        m.addAttribute("colors", validator.colors());
    }

    /** Saves the fields, then adds the new uploads and links; the links are checked before anything changes. */
    @PostMapping("/products/{id}/edit")
    String edit(@PathVariable UUID id, @RequestParam(defaultValue = "") String name, @RequestParam(defaultValue = "") String category, @RequestParam(required = false) BigDecimal price,
                @RequestParam(defaultValue = "") String description, @RequestParam(defaultValue = "") String color, @RequestParam(defaultValue = "") String sourceUrl,
                @RequestParam(required = false) List<MultipartFile> photos, @RequestParam(defaultValue = "") String photoLinks,
                @RequestParam(required = false) List<UUID> removeImage, @RequestParam(required = false) UUID coverImage, @RequestParam(defaultValue = "false") boolean removeVideo,
                @RequestParam(required = false) MultipartFile video, @RequestParam(defaultValue = "") String videoLink,
                Model m, HttpSession s, Principal p, HttpServletResponse response) {
        layout.fill(m, s, p);
        AppUser me = currentUser.require(p);
        Product product = products.getForChange(id, me);
        UpdateProduct change = new UpdateProduct(name, category, price, description, color, sourceUrl);
        try {
            updateValidator.validate(change);
            if (price == null) throw new BadRequestException("Price must be between 300 and 100 000 000 Ar.");
            lines(photoLinks).forEach(validator::validateImageLink);
            validator.validateVideo(video, videoLink);
            Product updated = products.update(id, mapper.toDomain(change), me);
            List<UUID> removed = removeImage == null ? List.of() : removeImage;
            removed.forEach(imageId -> products.removePhoto(id, imageId, me));
            if (photos != null) photos.stream().filter(photo -> !photo.isEmpty()).forEach(photo -> products.addPhoto(id, mapper.toDomain(photo), me));
            lines(photoLinks).forEach(link -> products.addPhotoLink(id, link, me));
            if (coverImage != null && !removed.contains(coverImage)) products.setCover(id, coverImage, me);
            if (video != null && !video.isEmpty()) products.setVideoUpload(id, mapper.toDomain(video), me);
            else if (!videoLink.isBlank()) products.setVideoLink(id, videoLink.trim(), me);
            else if (removeVideo) products.removeVideo(id, me);
            return "redirect:" + paths.product(updated);
        } catch (BadRequestException | BadGatewayException e) {
            response.setStatus(e.status().value());
            editModel(products.getForChange(id, me), m);
            m.addAttribute("error", e.getMessage());
            m.addAttribute("name", name.trim()); m.addAttribute("category", category.trim()); m.addAttribute("price", price);
            m.addAttribute("description", description.trim()); m.addAttribute("sourceUrl", sourceUrl.trim()); m.addAttribute("color", color);
            m.addAttribute("photoLinks", photoLinks.trim()); m.addAttribute("videoLink", videoLink.trim());
            return "product-edit";
        }
    }

    /** Sets the video of a product from an uploaded file or a link. */
    @PostMapping("/products/{id}/video")
    String setVideo(@PathVariable UUID id, @RequestParam(required = false) MultipartFile video, @RequestParam(defaultValue = "") String videoLink,
                    Model m, HttpSession s, Principal p, HttpServletResponse response) {
        layout.fill(m, s, p);
        AppUser me = currentUser.require(p);
        try {
            validator.validateVideo(video, videoLink);
            if (video != null && !video.isEmpty()) products.setVideoUpload(id, mapper.toDomain(video), me);
            else if (videoLink.isBlank()) throw new BadRequestException("Choose a video file or give a video link.");
            else products.setVideoLink(id, videoLink.trim(), me);
            return "redirect:/products/" + id + "/edit";
        } catch (BadRequestException | BadGatewayException e) {
            response.setStatus(e.status().value());
            Product product = products.getForChange(id, me);
            editModel(product, m);
            editValues(product, m);
            m.addAttribute("error", e.getMessage());
            return "product-edit";
        }
    }

    @PostMapping("/products/{id}/video/delete")
    String removeVideo(@PathVariable UUID id, Principal p) {
        products.removeVideo(id, currentUser.require(p));
        return "redirect:/products/" + id + "/edit";
    }

    @PostMapping("/products/{id}/photos/{imageId}/delete")
    String removePhoto(@PathVariable UUID id, @PathVariable UUID imageId, Principal p) {
        products.removePhoto(id, imageId, currentUser.require(p));
        return "redirect:/products/" + id + "/edit";
    }

    @PostMapping("/products/{id}/photos/{imageId}/cover")
    String setCover(@PathVariable UUID id, @PathVariable UUID imageId, Principal p) {
        products.setCover(id, imageId, currentUser.require(p));
        return "redirect:/products/" + id + "/edit";
    }

    @PostMapping("/products/{id}/delete")
    String delete(@PathVariable UUID id, Principal p) {
        products.delete(id, currentUser.require(p));
        return "redirect:/profile";
    }
}

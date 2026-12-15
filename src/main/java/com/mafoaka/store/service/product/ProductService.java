package com.mafoaka.store.service.product;

import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.product.ProductAction;
import com.mafoaka.store.model.product.ProductActionResult;
import com.mafoaka.store.model.product.ProductDraft;
import com.mafoaka.store.model.product.ProductImage;
import com.mafoaka.store.model.product.Upload;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.repository.CartItemRepository;
import com.mafoaka.store.repository.FavoriteRepository;
import com.mafoaka.store.repository.ProductImageRepository;
import com.mafoaka.store.repository.ProductRepository;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ProductService {
    private static final int SIMILAR_COUNT = 4;
    private static final int MAX_FILE_NAME_LENGTH = 120;
    private final ProductRepository products;
    private final ProductImageRepository images;
    private final CartItemRepository cartItems;
    private final FavoriteRepository favorites;
    private final ImageStore imageStore;
    private final FileStore fileStore;

    ProductService(ProductRepository products, ProductImageRepository images, CartItemRepository cartItems, FavoriteRepository favorites,
                   ImageStore imageStore, FileStore fileStore) {
        this.products = products; this.images = images; this.cartItems = cartItems; this.favorites = favorites; this.imageStore = imageStore; this.fileStore = fileStore;
    }

    /** The products of a category; the "digital" category means the digital flag, whatever category the seller typed. */
    public List<Product> list(String category) {
        List<Product> found = category == null || category.isBlank() ? products.findAll() : category.equalsIgnoreCase("digital") ? products.findDigital() : products.findByCategory(category);
        return found.stream().filter(Product::listed).toList();
    }

    /** A page of products ordered by name; the "digital" category means the digital flag and the query matches the name or the category. Unlisted products appear only to their seller or an admin, when listing that seller's products. */
    public List<Product> list(String category, UUID ownerId, String query, AppUser viewer, int page, int pageSize) {
        boolean digitalOnly = category != null && category.equalsIgnoreCase("digital");
        return products.findPage(digitalOnly || category == null || category.isBlank() ? null : category, digitalOnly, ownerId, trimmedOrNull(query),
                ownerId != null && canManage(ownerId, viewer), page, pageSize);
    }

    private boolean canManage(UUID ownerId, AppUser actor) { return actor != null && (actor.admin() || actor.id().equals(ownerId)); }

    private String trimmedOrNull(String text) { return text == null || text.isBlank() ? null : text.trim(); }

    public Product get(UUID productId) {
        return products.findById(productId).orElseThrow(() -> new NotFoundException("Product " + productId + " does not exist."));
    }

    /** A product that is not listed does not exist for anyone but its seller and the admins. */
    public Product get(UUID productId, AppUser viewer) {
        Product product = get(productId);
        if (!product.listed() && !canManage(product.ownerId(), viewer)) throw new NotFoundException("Product " + productId + " does not exist.");
        return product;
    }

    public Optional<Product> findById(UUID productId) { return products.findById(productId); }

    public List<Product> findByOwnerId(UUID ownerId) { return products.findByOwnerId(ownerId); }

    /** The products of a seller whose name or category contains the text, ignoring case; every product when the text is blank. */
    public List<Product> findByOwnerId(UUID ownerId, String text) {
        return trimmedOrNull(text) == null ? products.findByOwnerId(ownerId) : products.findByOwnerIdAndNameOrCategoryContaining(ownerId, text.trim());
    }

    /** The listed products among the ids. */
    public List<Product> findAllById(Collection<UUID> productIds) { return products.findAllById(productIds).stream().filter(Product::listed).toList(); }

    /** The seller's products matching the text; unlisted ones only for the seller or an admin. */
    public List<Product> findByOwnerId(UUID ownerId, String text, AppUser viewer) {
        List<Product> found = findByOwnerId(ownerId, text);
        return canManage(ownerId, viewer) ? found : found.stream().filter(Product::listed).toList();
    }

    /** Same category first, topped up with other products. */
    public List<Product> similar(Product product) {
        List<Product> similar = new ArrayList<>(products.findByCategory(product.category()).stream().filter(p -> p.listed() && !p.id().equals(product.id())).toList());
        if (similar.size() < SIMILAR_COUNT) products.findAll().stream()
                .filter(p -> p.listed() && !p.id().equals(product.id()) && similar.stream().noneMatch(s -> s.id().equals(p.id())))
                .limit(SIMILAR_COUNT - similar.size()).forEach(similar::add);
        return similar.subList(0, Math.min(SIMILAR_COUNT, similar.size()));
    }

    /** The photos in display order; a photo saved before galleries existed lives on the product only. */
    public List<ProductImage> gallery(Product product) {
        List<ProductImage> gallery = images.findByProductId(product.id());
        if (gallery.isEmpty() && product.imageKey() != null) return List.of(ProductImage.builder().productId(product.id()).imageKey(product.imageKey()).position(0).build());
        return gallery;
    }

    public Product publish(ProductDraft draft) {
        List<String> imageKeys = new ArrayList<>();
        String fileKey;
        try {
            for (Upload photo : draft.photos()) imageKeys.add(imageStore.save(photo));
            fileKey = fileStore.save(draft.file());
        } catch (BadRequestException | BadGatewayException e) {
            imageKeys.forEach(imageStore::delete);
            throw e;
        }
        Product saved = products.save(Product.builder().name(draft.name()).category(draft.category()).digital(true).color(draft.color())
                .price(draft.price().setScale(0, RoundingMode.HALF_UP)).ownerId(draft.ownerId()).delivery(emptyToNull(draft.delivery()))
                .description(emptyToNull(draft.description())).fileKey(fileKey).fileName(fileName(draft.file()))
                .imageKey(imageKeys.isEmpty() ? null : imageKeys.get(0)).build());
        for (int position = 0; position < imageKeys.size(); position++)
            images.save(ProductImage.builder().productId(saved.id()).imageKey(imageKeys.get(position)).position(position).build());
        return saved;
    }

    private String emptyToNull(String text) { return text == null || text.isEmpty() ? null : text; }

    private String fileName(Upload file) {
        String name = Objects.requireNonNullElse(file.fileName(), "file").replaceAll(".*[/\\\\]", "").replaceAll("[^\\w.\\- ]", "_");
        return name.length() > MAX_FILE_NAME_LENGTH ? name.substring(name.length() - MAX_FILE_NAME_LENGTH) : name;
    }

    public Product unlist(UUID productId, AppUser actor) { return setListed(productId, actor, false, "Only the seller or an admin can unlist this product."); }

    public Product relist(UUID productId, AppUser actor) { return setListed(productId, actor, true, "Only the seller or an admin can relist this product."); }

    /** The product saved with the flag: unlisting hides it and loses nothing. */
    private Product setListed(UUID productId, AppUser actor, boolean listed, String forbidden) {
        Product product = get(productId);
        if (!canManage(product.ownerId(), actor)) throw new ForbiddenException(forbidden);
        return product.listed() == listed ? product : products.save(product.toBuilder().listed(listed).build());
    }

    /** One result per distinct id, in order: a product that is missing or not the actor's is reported, never aborts the others. */
    public List<ProductActionResult> apply(ProductAction action, List<UUID> productIds, AppUser actor) {
        return productIds.stream().distinct().map(productId -> applyTo(action, productId, actor)).toList();
    }

    private ProductActionResult applyTo(ProductAction action, UUID productId, AppUser actor) {
        try {
            Product product = switch (action) {
                case UNLIST -> unlist(productId, actor);
                case RELIST -> relist(productId, actor);
                case DELETE -> delete(productId, actor);
            };
            return new ProductActionResult(productId, action, product, null);
        } catch (NotFoundException | ForbiddenException e) {
            return new ProductActionResult(productId, action, null, e.getMessage());
        }
    }

    /** Removes the product from the carts and the favorites, then deletes it with its photos. Only the seller or an admin may. */
    public Product delete(UUID productId, AppUser actor) {
        Product product = get(productId);
        if (!canManage(product.ownerId(), actor)) throw new ForbiddenException("Only the seller or an admin can delete this product.");
        cartItems.deleteByProductId(productId);
        favorites.deleteByProductId(productId);
        products.delete(product);
        images.findByProductId(productId).forEach(i -> imageStore.delete(i.imageKey()));
        imageStore.delete(product.imageKey()); // no-op when already removed above
        images.deleteByProductId(productId);
        return product;
    }
}

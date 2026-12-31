package com.mafoaka.store.service.product;

import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.product.ProductAction;
import com.mafoaka.store.model.product.ProductChange;
import com.mafoaka.store.model.product.ProductActionResult;
import com.mafoaka.store.model.product.ProductDraft;
import com.mafoaka.store.model.product.ProductPurge;
import com.mafoaka.store.model.product.ProductImage;
import com.mafoaka.store.model.product.Upload;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.video.VideoStore;
import com.mafoaka.store.repository.CartItemRepository;
import com.mafoaka.store.repository.FavoriteRepository;
import com.mafoaka.store.repository.ProductImageRepository;
import com.mafoaka.store.repository.ProductRepository;
import com.mafoaka.store.repository.UserRepository;
import com.mafoaka.store.model.product.Criterion;
import com.mafoaka.store.model.product.ProductAttribute;
import com.mafoaka.store.service.slug.Slugs;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ProductService {
    private static final int SIMILAR_COUNT = 4;
    private static final int MAX_FILE_NAME_LENGTH = 120, MAX_PHOTOS = 6;
    private final ProductRepository products;
    private final ProductImageRepository images;
    private final CartItemRepository cartItems;
    private final FavoriteRepository favorites;
    private final ImageStore imageStore;
    private final FileStore fileStore;
    private final VideoStore videoStore;
    private final Slugs slugs;
    private final UserRepository users;
    private static final UUID NO_SELLER = new UUID(0, 0);
    private final int archiveDays;

    ProductService(ProductRepository products, ProductImageRepository images, CartItemRepository cartItems, FavoriteRepository favorites,
                   ImageStore imageStore, FileStore fileStore, VideoStore videoStore, Slugs slugs, UserRepository users, @Value("${app.archive-days:30}") int archiveDays) {
        this.products = products; this.images = images; this.cartItems = cartItems; this.favorites = favorites; this.imageStore = imageStore; this.fileStore = fileStore; this.videoStore = videoStore;
        this.slugs = slugs; this.users = users; this.archiveDays = archiveDays;
    }

    /** How many days an archived product is kept before it is deleted. */
    public int archiveDays() { return archiveDays; }


    /**
     * A page of products ordered by name matching every criterion; the query matches the name or the category.
     * The category "digital" means the digital flag, and a seller is given by handle or id. Unlisted products appear only to
     * their seller or an admin, when the list is that one seller's products.
     */
    public List<Product> list(List<Criterion> criteria, String query, AppUser viewer, int page, int pageSize) {
        List<Criterion> resolved = criteria.stream().map(this::resolved).toList();
        List<UUID> sellerIds = resolved.stream().filter(criterion -> criterion.attribute() == ProductAttribute.SELLER && !criterion.exclude())
                .map(criterion -> UUID.fromString(criterion.value())).distinct().toList();
        return products.findPage(resolved, trimmedOrNull(query), sellerIds.size() == 1 && canManage(sellerIds.get(0), viewer), page, pageSize);
    }

    private Criterion resolved(Criterion criterion) {
        if (criterion.attribute() == ProductAttribute.CATEGORY && criterion.value().equalsIgnoreCase("digital"))
            return new Criterion(ProductAttribute.DIGITAL, "true", criterion.exclude());
        if (criterion.attribute() != ProductAttribute.SELLER) return criterion;
        return new Criterion(ProductAttribute.SELLER, sellerId(criterion.value()).toString(), criterion.exclude());
    }

    /** An unknown seller is an id no product has, so the criterion matches nothing (or excludes nothing). */
    private UUID sellerId(String handleOrId) {
        try {
            return UUID.fromString(handleOrId);
        } catch (IllegalArgumentException notAnId) {
            return users.findByHandle(handleOrId).map(AppUser::id).orElse(NO_SELLER);
        }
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

    /** Adds an uploaded photo at the end of the gallery; it becomes the cover when the product has none. The seller or an admin may. */
    public ProductImage addPhoto(UUID productId, Upload photo, AppUser actor) {
        return addImage(productId, actor, () -> ProductImage.builder().imageKey(imageStore.save(photo)));
    }

    /** Adds an image link at the end of the gallery. Nothing is downloaded: the pages show the image from the link. */
    public ProductImage addPhotoLink(UUID productId, String url, AppUser actor) {
        return addImage(productId, actor, () -> ProductImage.builder().externalUrl(url));
    }

    private ProductImage addImage(UUID productId, AppUser actor, Supplier<ProductImage.Builder> image) {
        Product product = manageable(productId, actor, "add photos to");
        List<ProductImage> gallery = storedGallery(product);
        if (gallery.size() >= MAX_PHOTOS) throw new BadRequestException("A product has up to " + MAX_PHOTOS + " photos.");
        ProductImage saved = images.save(image.get().productId(productId).position(gallery.size()).build());
        List<ProductImage> after = new ArrayList<>(gallery);
        after.add(saved);
        syncCover(product, after);
        return saved;
    }

    /** Removes a photo, deletes its file when it was uploaded and closes the gap in the order. */
    public ProductImage removePhoto(UUID productId, UUID imageId, AppUser actor) {
        Product product = manageable(productId, actor, "remove photos from");
        List<ProductImage> gallery = new ArrayList<>(storedGallery(product));
        ProductImage removed = gallery.stream().filter(image -> imageId.equals(image.id())).findFirst()
                .orElseThrow(() -> new NotFoundException("Photo " + imageId + " of product " + productId + " does not exist."));
        gallery.remove(removed);
        images.delete(removed);
        if (removed.imageKey() != null) imageStore.delete(removed.imageKey());
        syncCover(product, renumber(gallery));
        return removed;
    }

    /** Replaces the video of a product with an uploaded file and deletes the previous upload. The seller or an admin may. */
    public Product setVideoUpload(UUID productId, Upload video, AppUser actor) {
        Product product = manageable(productId, actor, "add a video to");
        Product saved = products.save(product.toBuilder().videoKey(videoStore.save(video)).videoUrl(null).build());
        videoStore.delete(product.videoKey());
        return saved;
    }

    /** Replaces the video of a product with a link, a YouTube address or a video file, and deletes the previous upload. */
    public Product setVideoLink(UUID productId, String url, AppUser actor) {
        Product product = manageable(productId, actor, "add a video to");
        Product saved = products.save(product.toBuilder().videoKey(null).videoUrl(url).build());
        videoStore.delete(product.videoKey());
        return saved;
    }

    /** Removes the video and deletes its upload; returns the product as it was, to show what went. */
    public Product removeVideo(UUID productId, AppUser actor) {
        Product product = manageable(productId, actor, "remove the video of");
        if (product.videoKey() == null && product.videoUrl() == null) throw new NotFoundException("Product " + productId + " has no video.");
        products.save(product.toBuilder().videoKey(null).videoUrl(null).build());
        videoStore.delete(product.videoKey());
        return product;
    }

    /** Makes a photo the first one, which is the cover. */
    public Product setCover(UUID productId, UUID imageId, AppUser actor) {
        Product product = manageable(productId, actor, "change the photos of");
        List<ProductImage> gallery = new ArrayList<>(storedGallery(product));
        ProductImage cover = gallery.stream().filter(image -> imageId.equals(image.id())).findFirst()
                .orElseThrow(() -> new NotFoundException("Photo " + imageId + " of product " + productId + " does not exist."));
        gallery.remove(cover);
        gallery.add(0, cover);
        return syncCover(product, renumber(gallery));
    }

    /** The product its seller or an admin is about to change. */
    public Product getForChange(UUID productId, AppUser actor) { return manageable(productId, actor, "change"); }

    /** Changes the fields that are set; the seller or an admin may. */
    public Product update(UUID productId, ProductChange change, AppUser actor) {
        return change(productId, actor, "change", product -> product.toBuilder()
                .name(change.name() == null ? product.name() : change.name())
                .category(change.category() == null ? product.category() : change.category())
                .price(change.price() == null ? product.price() : change.price().setScale(0, RoundingMode.HALF_UP))
                .description(change.description() == null ? product.description() : emptyToNull(change.description()))
                .color(change.color() == null ? product.color() : change.color())
                .sourceUrl(change.sourceUrl() == null ? product.sourceUrl() : emptyToNull(change.sourceUrl())).build());
    }

    /** The saved photos; a cover kept on the product only, from before galleries existed, is saved as the first photo first. */
    private List<ProductImage> storedGallery(Product product) {
        List<ProductImage> stored = images.findByProductId(product.id());
        if (stored.isEmpty() && product.imageKey() != null) return List.of(images.save(ProductImage.builder().productId(product.id()).imageKey(product.imageKey()).position(0).build()));
        return stored;
    }

    private List<ProductImage> renumber(List<ProductImage> gallery) {
        List<ProductImage> ordered = new ArrayList<>();
        for (int position = 0; position < gallery.size(); position++) {
            ProductImage image = gallery.get(position);
            ordered.add(image.position() == position ? image : images.save(image.toBuilder().position(position).build()));
        }
        return ordered;
    }

    /** The product with the first photo of the gallery as its cover, an upload or a link. */
    private Product syncCover(Product product, List<ProductImage> gallery) {
        ProductImage cover = gallery.isEmpty() ? null : gallery.get(0);
        String imageKey = cover == null ? null : cover.imageKey(), coverUrl = cover == null ? null : cover.externalUrl();
        if (Objects.equals(imageKey, product.imageKey()) && Objects.equals(coverUrl, product.coverUrl())) return product;
        return products.save(product.toBuilder().imageKey(imageKey).coverUrl(coverUrl).build());
    }

    private Product manageable(UUID productId, AppUser actor, String verb) {
        Product product = get(productId);
        if (!canManage(product.ownerId(), actor)) throw new ForbiddenException("Only the seller or an admin can " + verb + " this product.");
        return product;
    }

    /** A product published without a file is a physical one. */
    public Product publish(ProductDraft draft) {
        List<String> imageKeys = new ArrayList<>();
        String fileKey, videoKey = null;
        try {
            for (Upload photo : draft.photos()) imageKeys.add(imageStore.save(photo));
            videoKey = draft.video() == null ? null : videoStore.save(draft.video());
            fileKey = draft.file() == null ? null : fileStore.save(draft.file());
        } catch (BadRequestException | BadGatewayException e) {
            imageKeys.forEach(imageStore::delete);
            videoStore.delete(videoKey);
            throw e;
        }
        List<String> photoLinks = draft.photoLinks() == null ? List.of() : draft.photoLinks();
        Product saved = products.save(Product.builder().name(draft.name()).slug(slugFor(draft.ownerId(), draft.name())).category(draft.category()).digital(draft.file() != null).color(draft.color())
                .price(draft.price().setScale(0, RoundingMode.HALF_UP)).ownerId(draft.ownerId()).deliveryText(emptyToNull(draft.deliveryText()))
                .description(emptyToNull(draft.description())).sourceUrl(emptyToNull(draft.sourceUrl())).videoKey(videoKey).videoUrl(emptyToNull(draft.videoLink())).fileKey(fileKey).fileName(draft.file() == null ? null : fileName(draft.file()))
                .imageKey(imageKeys.isEmpty() ? null : imageKeys.get(0)).coverUrl(imageKeys.isEmpty() && !photoLinks.isEmpty() ? photoLinks.get(0) : null).build());
        for (int position = 0; position < imageKeys.size(); position++)
            images.save(ProductImage.builder().productId(saved.id()).imageKey(imageKeys.get(position)).position(position).build());
        for (int index = 0; index < photoLinks.size(); index++)
            images.save(ProductImage.builder().productId(saved.id()).externalUrl(photoLinks.get(index)).position(imageKeys.size() + index).build());
        return saved;
    }

    /** The slug is set once: renaming a product keeps its URL. */
    private String slugFor(UUID ownerId, String name) { return slugs.productSlug(name, slug -> products.existsByOwnerIdAndSlug(ownerId, slug)); }

    /** The product at a readable URL: the seller's handle resolves to ownerId, then the slug within that seller; hidden products follow get(id, viewer). */
    public Product getBySlug(UUID ownerId, String slug, AppUser viewer) {
        return products.findByOwnerIdAndSlug(ownerId, slug).map(product -> get(product.id(), viewer))
                .orElseThrow(() -> new NotFoundException("Product " + slug + " does not exist."));
    }

    /** Gives a slug to the products saved before slugs existed. */
    public void fillMissingSlugs() {
        products.findAll().stream().filter(product -> product.slug() == null)
                .forEach(product -> products.save(product.toBuilder().slug(slugFor(product.ownerId(), product.name())).build()));
    }

    private String emptyToNull(String text) { return text == null || text.isEmpty() ? null : text; }

    private String fileName(Upload file) {
        String name = Objects.requireNonNullElse(file.fileName(), "file").replaceAll(".*[/\\\\]", "").replaceAll("[^\\w.\\- ]", "_");
        return name.length() > MAX_FILE_NAME_LENGTH ? name.substring(name.length() - MAX_FILE_NAME_LENGTH) : name;
    }

    public Product unlist(UUID productId, AppUser actor) { return change(productId, actor, "unlist", product -> product.listed() ? product.toBuilder().listed(false).build() : product); }

    /** Lists the product again; an archived product leaves the archive. */
    public Product relist(UUID productId, AppUser actor) {
        return change(productId, actor, "relist", product -> product.listed() && !product.archived() ? product : product.toBuilder().listed(true).archivedAt(null).build());
    }

    /** Hides the product and deletes it after the archive days; until then it can be restored. */
    public Product archive(UUID productId, AppUser actor) {
        return change(productId, actor, "archive", product -> product.archived() ? product : product.toBuilder().listed(false).archivedAt(Instant.now()).build());
    }

    /** Takes the product out of the archive, still unlisted. */
    public Product restore(UUID productId, AppUser actor) { return change(productId, actor, "restore", product -> product.archived() ? product.toBuilder().archivedAt(null).build() : product); }

    /** The product saved with the change, which loses nothing; the seller or an admin may. */
    private Product change(UUID productId, AppUser actor, String verb, UnaryOperator<Product> change) {
        Product product = manageable(productId, actor, verb);
        Product changed = change.apply(product);
        return changed == product ? product : products.save(changed);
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
                case ARCHIVE -> archive(productId, actor);
                case RESTORE -> restore(productId, actor);
                case DELETE -> delete(productId, actor);
            };
            return new ProductActionResult(productId, action, product, null);
        } catch (NotFoundException | ForbiddenException e) {
            return new ProductActionResult(productId, action, null, e);
        }
    }

    /** Removes the product from the carts and the favorites, then deletes it with its photos. Only the seller or an admin may. */
    public Product delete(UUID productId, AppUser actor) {
        Product product = get(productId);
        if (!canManage(product.ownerId(), actor)) throw new ForbiddenException("Only the seller or an admin can delete this product.");
        return remove(product);
    }

    /** Deletes the products archived for more than the archive days. Only an admin may ask for it. */
    public ProductPurge purgeArchived(AppUser actor) {
        if (!actor.admin()) throw new ForbiddenException("Only an admin can purge the archived products.");
        return purgeArchived();
    }

    /** The scheduled purge: deletes the products archived for more than the archive days. */
    public ProductPurge purgeArchived() {
        Instant cutoff = Instant.now().minus(Duration.ofDays(archiveDays));
        return new ProductPurge(cutoff, products.findByArchivedAtBefore(cutoff).stream().map(product -> remove(product).id()).toList());
    }

    private Product remove(Product product) {
        UUID productId = product.id();
        cartItems.deleteByProductId(productId);
        favorites.deleteByProductId(productId);
        products.delete(product);
        images.findByProductId(productId).forEach(i -> imageStore.delete(i.imageKey()));
        imageStore.delete(product.imageKey()); // no-op when already removed above
        videoStore.delete(product.videoKey());
        images.deleteByProductId(productId);
        return product;
    }
}

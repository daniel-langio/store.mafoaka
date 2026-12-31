package com.mafoaka.store.service.product;

import com.mafoaka.store.service.video.VideoStore;
import com.mafoaka.store.repository.UserRepository;
import com.mafoaka.store.model.product.ProductAttribute;
import com.mafoaka.store.model.product.Criterion;
import com.mafoaka.store.service.slug.Slugs;
import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.product.ProductAction;
import com.mafoaka.store.model.product.ProductChange;
import com.mafoaka.store.model.product.ProductActionResult;
import com.mafoaka.store.model.product.ProductDraft;
import com.mafoaka.store.model.product.ProductImage;
import com.mafoaka.store.model.product.Upload;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.model.user.Role;
import com.mafoaka.store.repository.CartItemRepository;
import com.mafoaka.store.repository.FavoriteRepository;
import com.mafoaka.store.repository.ProductImageRepository;
import com.mafoaka.store.repository.ProductRepository;
import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ProductServiceTest {
    private final ProductRepository products = mock(ProductRepository.class);
    private final ProductImageRepository images = mock(ProductImageRepository.class);
    private final CartItemRepository cartItems = mock(CartItemRepository.class);
    private final FavoriteRepository favorites = mock(FavoriteRepository.class);
    private final ImageStore imageStore = mock(ImageStore.class);
    private final FileStore fileStore = mock(FileStore.class);
    private final UserRepository users = mock(UserRepository.class);
    private final VideoStore videoStore = mock(VideoStore.class);
    private final ProductService service = new ProductService(products, images, cartItems, favorites, imageStore, fileStore, videoStore, new Slugs(), users, 30);

    private Product product(String category) { return Product.builder().id(randomUUID()).category(category).build(); }

    @Test void getsAProductOrFailsWithNotFound() {
        Product product = product("Home");
        when(products.findById(product.id())).thenReturn(Optional.of(product));
        assertSame(product, service.get(product.id()));
        assertEquals(Optional.of(product), service.findById(product.id()));
        UUID missing = randomUUID();
        when(products.findById(missing)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.get(missing));
    }

    @Test void delegatesOwnerAndIdLookups() {
        UUID ownerId = randomUUID();
        List<Product> owned = List.of(product("Home"));
        when(products.findByOwnerId(ownerId)).thenReturn(owned);
        when(products.findAllById(List.of(ownerId))).thenReturn(owned);
        assertEquals(owned, service.findByOwnerId(ownerId));
        assertEquals(owned, service.findAllById(List.of(ownerId)));
    }

    @Test void similarProductsAreTheSameCategoryToppedUpWithOthers() {
        Product current = product("Home"), sameCategory = product("Home");
        List<Product> others = List.of(product("A"), product("B"), product("C"), product("D"));
        when(products.findByCategory("Home")).thenReturn(List.of(current, sameCategory));
        when(products.findAll()).thenReturn(java.util.stream.Stream.concat(java.util.stream.Stream.of(current, sameCategory), others.stream()).toList());
        List<Product> similar = service.similar(current);
        assertEquals(4, similar.size());
        assertEquals(sameCategory, similar.get(0));
        assertFalse(similar.contains(current));
    }

    @Test void galleryFallsBackToTheCoverPhotoOfTheProduct() {
        Product withCover = product("Home").toBuilder().imageKey("key").build();
        when(images.findByProductId(withCover.id())).thenReturn(List.of());
        assertEquals("key", service.gallery(withCover).get(0).imageKey());
        Product bare = product("Home");
        when(images.findByProductId(bare.id())).thenReturn(List.of());
        assertTrue(service.gallery(bare).isEmpty());
        ProductImage photo = ProductImage.builder().imageKey("k").build();
        when(images.findByProductId(withCover.id())).thenReturn(List.of(photo));
        assertEquals(List.of(photo), service.gallery(withCover));
    }

    private ProductDraft draft(UUID ownerId, List<Upload> photos) {
        return new ProductDraft(ownerId, "Zine", "Print", new BigDecimal("1500.4"), "#89b2c4", "", "Thanks", new Upload("C:\\docs\\my zine!.pdf", new byte[]{1}), photos, null, List.of(), null, null);
    }

    @Test void publishStoresThePhotosTheFileAndTheProduct() {
        UUID ownerId = randomUUID();
        Upload first = new Upload("a.png", new byte[]{1}), second = new Upload("b.png", new byte[]{2});
        when(imageStore.save(first)).thenReturn("k1");
        when(imageStore.save(second)).thenReturn("k2");
        when(fileStore.save(any(Upload.class))).thenReturn("fileKey");
        when(products.save(any(Product.class))).thenAnswer(i -> ((Product) i.getArgument(0)).toBuilder().id(randomUUID()).build());
        Product saved = service.publish(draft(ownerId, List.of(first, second)));
        assertEquals(new BigDecimal("1500"), saved.price());
        assertEquals(ownerId, saved.ownerId());
        assertTrue(saved.digital());
        assertNull(saved.description());
        assertEquals("Thanks", saved.deliveryText());
        assertEquals("k1", saved.imageKey());
        assertEquals("fileKey", saved.fileKey());
        assertEquals("my zine_.pdf", saved.fileName());
        assertEquals("zine", saved.slug());
        ArgumentCaptor<ProductImage> photos = ArgumentCaptor.forClass(ProductImage.class);
        verify(images, times(2)).save(photos.capture());
        assertEquals("k2", photos.getAllValues().get(1).imageKey());
        assertEquals(1, photos.getAllValues().get(1).position());
        assertEquals(saved.id(), photos.getAllValues().get(1).productId());
    }

    @Test void publishWithoutPhotosKeepsTheCoverEmptyAndShortensALongFileName() {
        when(fileStore.save(any(Upload.class))).thenReturn("fileKey");
        when(products.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));
        ProductDraft longName = new ProductDraft(randomUUID(), "Zine", "Print", BigDecimal.TEN, "#89b2c4", "text", null, new Upload("x".repeat(200) + ".zip", new byte[]{1}), List.of(), null, List.of(), null, null);
        Product saved = service.publish(longName);
        assertNull(saved.imageKey());
        assertEquals("text", saved.description());
        assertEquals(120, saved.fileName().length());
        assertTrue(saved.fileName().endsWith(".zip"));
        verifyNoInteractions(images);
    }

    @Test void publishDeletesTheStoredPhotosWhenTheFileIsRejected() {
        Upload photo = new Upload("a.png", new byte[]{1});
        when(imageStore.save(photo)).thenReturn("k1");
        when(fileStore.save(any(Upload.class))).thenThrow(new BadRequestException("no file"));
        assertThrows(BadRequestException.class, () -> service.publish(draft(randomUUID(), List.of(photo))));
        verify(imageStore).delete("k1");
        verify(products, never()).save(any());
    }

    @Test void theSellerDeletesTheirProductWithItsPhotosCartsAndFavorites() {
        AppUser seller = AppUser.builder().id(randomUUID()).build();
        Product product = product("Home").toBuilder().ownerId(seller.id()).imageKey("cover").build();
        when(products.findById(product.id())).thenReturn(Optional.of(product));
        when(images.findByProductId(product.id())).thenReturn(List.of(ProductImage.builder().imageKey("k1").build()));
        assertSame(product, service.delete(product.id(), seller));
        verify(cartItems).deleteByProductId(product.id());
        verify(favorites).deleteByProductId(product.id());
        verify(products).delete(product);
        verify(imageStore).delete("k1");
        verify(imageStore).delete("cover");
        verify(images).deleteByProductId(product.id());
    }

    @Test void anAdminDeletesAnotherSellersProduct() {
        AppUser admin = AppUser.builder().id(randomUUID()).role(Role.ADMIN).build();
        Product product = product("Home").toBuilder().ownerId(randomUUID()).build();
        when(products.findById(product.id())).thenReturn(Optional.of(product));
        assertDoesNotThrow(() -> service.delete(product.id(), admin));
        verify(products).delete(product);
    }

    @Test void aSellerCannotDeleteAnotherSellersProduct() {
        AppUser other = AppUser.builder().id(randomUUID()).build();
        Product product = product("Home").toBuilder().ownerId(randomUUID()).build();
        when(products.findById(product.id())).thenReturn(Optional.of(product));
        assertThrows(ForbiddenException.class, () -> service.delete(product.id(), other));
        verify(products, never()).delete(any());
    }

    private Criterion criterion(ProductAttribute attribute, String value, boolean exclude) { return new Criterion(attribute, value, exclude); }

    @Test void listsAPageMatchingTheCriteriaWithTheDigitalCategoryAsTheFlagAndSellersByHandle() {
        UUID ownerId = randomUUID();
        when(users.findByHandle("zed")).thenReturn(Optional.of(AppUser.builder().id(ownerId).build()));
        when(users.findByHandle("nobody")).thenReturn(Optional.empty());
        List<Product> page = List.of(product("Home"));
        when(products.findPage(List.of(criterion(ProductAttribute.CATEGORY, "Home", false), criterion(ProductAttribute.SELLER, ownerId.toString(), true)), "lamp", false, 2, 10)).thenReturn(page);
        assertEquals(page, service.list(List.of(criterion(ProductAttribute.CATEGORY, "Home", false), criterion(ProductAttribute.SELLER, "zed", true)), " lamp ", null, 2, 10));
        when(products.findPage(List.of(criterion(ProductAttribute.DIGITAL, "true", true)), null, false, 1, 20)).thenReturn(page);
        assertEquals(page, service.list(List.of(criterion(ProductAttribute.CATEGORY, "Digital", true)), " ", null, 1, 20));
        when(products.findPage(List.of(criterion(ProductAttribute.SELLER, new UUID(0, 0).toString(), false)), null, false, 1, 20)).thenReturn(List.of());
        assertEquals(List.of(), service.list(List.of(criterion(ProductAttribute.SELLER, "nobody", false)), null, null, 1, 20));
    }

    @Test void findsASellersProductsByNameOrCategoryWhenTheTextIsNotBlank() {
        UUID ownerId = randomUUID();
        List<Product> owned = List.of(product("Home")), matching = List.of(product("Print"));
        when(products.findByOwnerId(ownerId)).thenReturn(owned);
        when(products.findByOwnerIdAndNameOrCategoryContaining(ownerId, "zine")).thenReturn(matching);
        assertEquals(owned, service.findByOwnerId(ownerId, null));
        assertEquals(owned, service.findByOwnerId(ownerId, "  "));
        assertEquals(matching, service.findByOwnerId(ownerId, " zine "));
    }

    private AppUser admin() { return AppUser.builder().id(randomUUID()).role(Role.ADMIN).build(); }

    private Product owned(UUID ownerId, boolean listed) {
        Product product = Product.builder().id(randomUUID()).ownerId(ownerId).category("Home").listed(listed).build();
        when(products.findById(product.id())).thenReturn(Optional.of(product));
        return product;
    }

    @Test void publicListsKeepOnlyListedProducts() {
        Product shown = product("Home"), hidden = product("Home").toBuilder().listed(false).build();
        when(products.findAllById(List.of(shown.id(), hidden.id()))).thenReturn(List.of(shown, hidden));
        assertEquals(List.of(shown), service.findAllById(List.of(shown.id(), hidden.id())));
        Product current = product("Home");
        when(products.findByCategory("Home")).thenReturn(List.of(current, shown, hidden));
        assertEquals(List.of(shown), service.similar(current));
    }

    @Test void aPageIncludesUnlistedProductsOnlyForTheirSellerOrAnAdmin() {
        UUID ownerId = randomUUID();
        AppUser seller = AppUser.builder().id(ownerId).build();
        List<Criterion> bySeller = List.of(criterion(ProductAttribute.SELLER, ownerId.toString(), false));
        List<Product> page = List.of(product("Home"));
        when(products.findPage(bySeller, null, true, 1, 20)).thenReturn(page);
        when(products.findPage(bySeller, null, false, 1, 20)).thenReturn(List.of());
        assertEquals(page, service.list(bySeller, null, seller, 1, 20));
        assertEquals(page, service.list(bySeller, null, admin(), 1, 20));
        assertEquals(List.of(), service.list(bySeller, null, AppUser.builder().id(randomUUID()).build(), 1, 20));
        assertEquals(List.of(), service.list(bySeller, null, null, 1, 20));
        List<Criterion> twoSellers = List.of(bySeller.get(0), criterion(ProductAttribute.SELLER, randomUUID().toString(), false));
        when(products.findPage(twoSellers, null, false, 1, 20)).thenReturn(List.of());
        assertEquals(List.of(), service.list(twoSellers, null, admin(), 1, 20));
    }

    @Test void anUnlistedProductDoesNotExistForAnyoneButItsSellerAndAdmins() {
        UUID ownerId = randomUUID();
        AppUser seller = AppUser.builder().id(ownerId).build();
        Product hidden = owned(ownerId, false), shown = owned(ownerId, true);
        assertSame(shown, service.get(shown.id(), null));
        assertSame(hidden, service.get(hidden.id(), seller));
        assertSame(hidden, service.get(hidden.id(), admin()));
        assertEquals("Product " + hidden.id() + " does not exist.", assertThrows(NotFoundException.class, () -> service.get(hidden.id(), null)).getMessage());
        assertThrows(NotFoundException.class, () -> service.get(hidden.id(), AppUser.builder().id(randomUUID()).build()));
    }

    @Test void aSellersProductsHideTheUnlistedOnesFromOthers() {
        UUID ownerId = randomUUID();
        Product shown = product("Home"), hidden = product("Home").toBuilder().listed(false).build();
        when(products.findByOwnerId(ownerId)).thenReturn(List.of(shown, hidden));
        assertEquals(List.of(shown, hidden), service.findByOwnerId(ownerId, "", AppUser.builder().id(ownerId).build()));
        assertEquals(List.of(shown, hidden), service.findByOwnerId(ownerId, "", admin()));
        assertEquals(List.of(shown), service.findByOwnerId(ownerId, "", null));
        assertEquals(List.of(shown), service.findByOwnerId(ownerId, "", AppUser.builder().id(randomUUID()).build()));
    }

    @Test void theSellerUnlistsAndRelistsTheirProductWithoutLosingIt() {
        UUID ownerId = randomUUID();
        AppUser seller = AppUser.builder().id(ownerId).build();
        Product shown = owned(ownerId, true), hidden = owned(ownerId, false);
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));
        assertFalse(service.unlist(shown.id(), seller).listed());
        assertTrue(service.relist(hidden.id(), admin()).listed());
        assertSame(shown, service.relist(shown.id(), seller));
        assertSame(hidden, service.unlist(hidden.id(), seller));
        verify(products, times(2)).save(any(Product.class));
        verify(products, never()).delete(any());
    }

    @Test void nobodyElseUnlistsOrRelistsAProduct() {
        Product shown = owned(randomUUID(), true), hidden = owned(randomUUID(), false);
        AppUser other = AppUser.builder().id(randomUUID()).build();
        assertEquals("Only the seller or an admin can unlist this product.", assertThrows(ForbiddenException.class, () -> service.unlist(shown.id(), other)).getMessage());
        assertEquals("Only the seller or an admin can relist this product.", assertThrows(ForbiddenException.class, () -> service.relist(hidden.id(), other)).getMessage());
        assertThrows(NotFoundException.class, () -> service.unlist(randomUUID(), admin()));
        verify(products, never()).save(any(Product.class));
    }

    @Test void aBatchGivesOneResultPerDistinctProductAndReportsTheOnesItCannotDo() {
        UUID ownerId = randomUUID();
        AppUser seller = AppUser.builder().id(ownerId).build();
        Product mine = owned(ownerId, true), theirs = owned(randomUUID(), true);
        UUID missing = randomUUID();
        when(products.findById(missing)).thenReturn(Optional.empty());
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));
        List<ProductActionResult> results = service.apply(ProductAction.UNLIST, List.of(mine.id(), theirs.id(), missing, mine.id()), seller);
        assertEquals(3, results.size());
        assertFalse(results.get(0).product().listed());
        assertNull(results.get(0).error());
        assertEquals("Only the seller or an admin can unlist this product.", results.get(1).error().getMessage());
        assertEquals(HttpStatus.FORBIDDEN, results.get(1).error().status());
        assertNull(results.get(1).product());
        assertEquals("Product " + missing + " does not exist.", results.get(2).error().getMessage());
        assertEquals(HttpStatus.NOT_FOUND, results.get(2).error().status());
        assertEquals(List.of(mine.id(), theirs.id(), missing), results.stream().map(ProductActionResult::productId).toList());
    }

    @Test void aBatchRelistsAndDeletes() {
        UUID ownerId = randomUUID();
        AppUser seller = AppUser.builder().id(ownerId).build();
        Product hidden = owned(ownerId, false);
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));
        assertTrue(service.apply(ProductAction.RELIST, List.of(hidden.id()), seller).get(0).product().listed());
        when(images.findByProductId(hidden.id())).thenReturn(List.of());
        ProductActionResult deleted = service.apply(ProductAction.DELETE, List.of(hidden.id()), seller).get(0);
        assertEquals(ProductAction.DELETE, deleted.action());
        assertSame(hidden, deleted.product());
        verify(products).delete(hidden);
        Product others = owned(randomUUID(), true);
        assertEquals("Only the seller or an admin can delete this product.", service.apply(ProductAction.DELETE, List.of(others.id()), seller).get(0).error().getMessage());
    }

    @Test void archivingHidesTheProductAndStampsTheArchiveTimeWithoutLosingIt() {
        UUID ownerId = randomUUID();
        AppUser seller = AppUser.builder().id(ownerId).build();
        Product shown = owned(ownerId, true);
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));
        Product archived = service.archive(shown.id(), seller);
        assertFalse(archived.listed());
        assertTrue(archived.archived());
        assertNotNull(archived.archivedAt());
        verify(products, never()).delete(any());
        when(products.findById(shown.id())).thenReturn(Optional.of(archived));
        assertSame(archived, service.archive(shown.id(), admin()));
        verify(products, times(1)).save(any(Product.class));
    }

    @Test void restoringTakesAProductOutOfTheArchiveStillUnlistedAndRelistingDoesToo() {
        UUID ownerId = randomUUID();
        AppUser seller = AppUser.builder().id(ownerId).build();
        Product archived = owned(ownerId, false).toBuilder().archivedAt(java.time.Instant.parse("2026-12-01T00:00:00Z")).build();
        when(products.findById(archived.id())).thenReturn(Optional.of(archived));
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));
        Product restored = service.restore(archived.id(), seller);
        assertFalse(restored.archived());
        assertFalse(restored.listed());
        Product relisted = service.relist(archived.id(), seller);
        assertTrue(relisted.listed());
        assertFalse(relisted.archived());
        Product plain = owned(ownerId, false);
        assertSame(plain, service.restore(plain.id(), seller));
    }

    @Test void nobodyElseArchivesOrRestoresAProduct() {
        Product shown = owned(randomUUID(), true);
        AppUser other = AppUser.builder().id(randomUUID()).build();
        assertEquals("Only the seller or an admin can archive this product.", assertThrows(ForbiddenException.class, () -> service.archive(shown.id(), other)).getMessage());
        assertEquals("Only the seller or an admin can restore this product.", assertThrows(ForbiddenException.class, () -> service.restore(shown.id(), other)).getMessage());
        verify(products, never()).save(any(Product.class));
    }

    @Test void aBatchArchivesAndRestores() {
        UUID ownerId = randomUUID();
        AppUser seller = AppUser.builder().id(ownerId).build();
        Product shown = owned(ownerId, true);
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));
        assertTrue(service.apply(ProductAction.ARCHIVE, List.of(shown.id()), seller).get(0).product().archived());
        assertFalse(service.apply(ProductAction.RESTORE, List.of(shown.id()), seller).get(0).product().archived());
    }

    @Test void thePurgeDeletesTheProductsArchivedForMoreThanTheArchiveDays() {
        Product old = owned(randomUUID(), false).toBuilder().archivedAt(java.time.Instant.parse("2026-01-01T00:00:00Z")).build();
        when(products.findByArchivedAtBefore(any(java.time.Instant.class))).thenReturn(List.of(old));
        when(images.findByProductId(old.id())).thenReturn(List.of());
        var purge = service.purgeArchived();
        assertEquals(List.of(old.id()), purge.productIds());
        verify(products).delete(old);
        verify(cartItems).deleteByProductId(old.id());
        var cutoff = ArgumentCaptor.forClass(java.time.Instant.class);
        verify(products).findByArchivedAtBefore(cutoff.capture());
        assertEquals(cutoff.getValue(), purge.archivedBefore());
        assertTrue(cutoff.getValue().isBefore(java.time.Instant.now().minus(java.time.Duration.ofDays(29))));
        assertTrue(cutoff.getValue().isAfter(java.time.Instant.now().minus(java.time.Duration.ofDays(31))));
        assertEquals(30, service.archiveDays());
    }

    @Test void onlyAnAdminAsksForAPurge() {
        when(products.findByArchivedAtBefore(any(java.time.Instant.class))).thenReturn(List.of());
        assertEquals(List.of(), service.purgeArchived(admin()).productIds());
        assertEquals("Only an admin can purge the archived products.", assertThrows(ForbiddenException.class, () -> service.purgeArchived(AppUser.builder().id(randomUUID()).build())).getMessage());
    }

    @Test void aProductPublishedWithoutAFileIsAPhysicalOne() {
        when(products.save(any(Product.class))).thenAnswer(call -> ((Product) call.getArgument(0)).toBuilder().id(randomUUID()).build());
        Product saved = service.publish(new ProductDraft(randomUUID(), "Chair", "Home", new BigDecimal("45000"), "#89b2c4", "Oak", "", null, List.of(), null, List.of(), null, null));
        assertFalse(saved.digital());
        assertNull(saved.fileKey());
        assertNull(saved.fileName());
        assertEquals("Oak", saved.description());
        verifyNoInteractions(fileStore);
    }

    @Test void aPhotoIsAddedAtTheEndOfTheGalleryAndBecomesTheCoverWhenThereIsNone() {
        UUID ownerId = randomUUID();
        AppUser seller = AppUser.builder().id(ownerId).build();
        Product bare = owned(ownerId, true);
        Upload upload = new Upload("a.png", new byte[]{1});
        when(images.findByProductId(bare.id())).thenReturn(List.of());
        when(imageStore.save(upload)).thenReturn("k1");
        when(images.save(any(ProductImage.class))).thenAnswer(call -> call.getArgument(0));
        ProductImage saved = service.addPhoto(bare.id(), upload, seller);
        assertEquals("k1", saved.imageKey());
        assertEquals(0, saved.position());
        assertEquals(bare.id(), saved.productId());
        ArgumentCaptor<Product> cover = ArgumentCaptor.forClass(Product.class);
        verify(products).save(cover.capture());
        assertEquals("k1", cover.getValue().imageKey());
    }

    @Test void aSecondPhotoKeepsTheCoverAndALegacyCoverBecomesTheFirstPhoto() {
        UUID ownerId = randomUUID();
        AppUser seller = AppUser.builder().id(ownerId).build();
        Product covered = owned(ownerId, true).toBuilder().imageKey("legacy").build();
        when(products.findById(covered.id())).thenReturn(Optional.of(covered));
        when(images.findByProductId(covered.id())).thenReturn(List.of());
        Upload upload = new Upload("b.png", new byte[]{2});
        when(imageStore.save(upload)).thenReturn("k2");
        when(images.save(any(ProductImage.class))).thenAnswer(call -> call.getArgument(0));
        ProductImage saved = service.addPhoto(covered.id(), upload, admin());
        assertEquals(1, saved.position());
        ArgumentCaptor<ProductImage> rows = ArgumentCaptor.forClass(ProductImage.class);
        verify(images, times(2)).save(rows.capture());
        assertEquals("legacy", rows.getAllValues().get(0).imageKey());
        verify(products, never()).save(any(Product.class));
    }

    @Test void aProductHoldsSixPhotosAtMostAndOnlyItsSellerOrAnAdminAddsOne() {
        UUID ownerId = randomUUID();
        Product full = owned(ownerId, true);
        List<ProductImage> six = java.util.stream.IntStream.range(0, 6).mapToObj(i -> ProductImage.builder().imageKey("k" + i).position(i).build()).toList();
        when(images.findByProductId(full.id())).thenReturn(six);
        Upload upload = new Upload("c.png", new byte[]{3});
        assertEquals("A product has up to 6 photos.", assertThrows(BadRequestException.class, () -> service.addPhoto(full.id(), upload, AppUser.builder().id(ownerId).build())).getMessage());
        assertEquals("Only the seller or an admin can add photos to this product.",
                assertThrows(ForbiddenException.class, () -> service.addPhoto(full.id(), upload, AppUser.builder().id(randomUUID()).build())).getMessage());
        verify(imageStore, never()).save(any(Upload.class));
    }

    @Test void aProductKeepsItsSourceUrlAndABlankOneIsNone() {
        when(products.save(any(Product.class))).thenAnswer(call -> ((Product) call.getArgument(0)).toBuilder().id(randomUUID()).build());
        String source = "https://www.facebook.com/ateliervola/posts/1001";
        assertEquals(source, service.publish(new ProductDraft(randomUUID(), "Chair", "Home", new BigDecimal("45000"), "#89b2c4", "Oak", "", null, List.of(), source, List.of(), null, null)).sourceUrl());
        assertNull(service.publish(new ProductDraft(randomUUID(), "Chair", "Home", new BigDecimal("45000"), "#89b2c4", "Oak", "", null, List.of(), "", List.of(), null, null)).sourceUrl());
    }

    private ProductImage photo(UUID productId, int position, String imageKey, String link) {
        return ProductImage.builder().id(randomUUID()).productId(productId).position(position).imageKey(imageKey).externalUrl(link).build();
    }

    @Test void anImageLinkIsStoredAsIsAndBecomesTheCoverOfAProductWithoutPhotos() {
        UUID ownerId = randomUUID();
        Product bare = owned(ownerId, true);
        String link = "https://scontent.example.net/v/t39/chaise.jpg?oe=6789ABCD";
        when(images.findByProductId(bare.id())).thenReturn(List.of());
        when(images.save(any(ProductImage.class))).thenAnswer(call -> call.getArgument(0));
        ProductImage saved = service.addPhotoLink(bare.id(), link, AppUser.builder().id(ownerId).build());
        assertEquals(link, saved.externalUrl());
        assertNull(saved.imageKey());
        assertEquals(link, saved.thumbUrl());
        assertEquals(link, saved.fullUrl());
        ArgumentCaptor<Product> cover = ArgumentCaptor.forClass(Product.class);
        verify(products).save(cover.capture());
        assertEquals(link, cover.getValue().coverUrl());
        assertNull(cover.getValue().imageKey());
        assertEquals(link, cover.getValue().thumbUrl());
        verifyNoInteractions(imageStore);
    }

    @Test void linksAndUploadsShareTheLimitOfSixPhotos() {
        UUID ownerId = randomUUID();
        Product full = owned(ownerId, true);
        when(images.findByProductId(full.id())).thenReturn(java.util.stream.IntStream.range(0, 6).mapToObj(i -> photo(full.id(), i, null, "https://img.example/" + i + ".jpg")).toList());
        assertEquals("A product has up to 6 photos.", assertThrows(BadRequestException.class, () -> service.addPhotoLink(full.id(), "https://img.example/7.jpg", AppUser.builder().id(ownerId).build())).getMessage());
        assertEquals("Only the seller or an admin can add photos to this product.",
                assertThrows(ForbiddenException.class, () -> service.addPhotoLink(full.id(), "https://img.example/7.jpg", AppUser.builder().id(randomUUID()).build())).getMessage());
    }

    @Test void removingTheCoverDeletesItsFileMovesTheNextPhotoFirstAndMakesItTheCover() {
        UUID ownerId = randomUUID();
        Product product = owned(ownerId, true).toBuilder().imageKey("k0").build();
        when(products.findById(product.id())).thenReturn(Optional.of(product));
        ProductImage first = photo(product.id(), 0, "k0", null), second = photo(product.id(), 1, null, "https://img.example/1.jpg");
        when(images.findByProductId(product.id())).thenReturn(List.of(first, second));
        when(images.save(any(ProductImage.class))).thenAnswer(call -> call.getArgument(0));
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));
        assertSame(first, service.removePhoto(product.id(), first.id(), AppUser.builder().id(ownerId).build()));
        verify(images).delete(first);
        verify(imageStore).delete("k0");
        ArgumentCaptor<ProductImage> moved = ArgumentCaptor.forClass(ProductImage.class);
        verify(images).save(moved.capture());
        assertEquals(second.id(), moved.getValue().id());
        assertEquals(0, moved.getValue().position());
        ArgumentCaptor<Product> cover = ArgumentCaptor.forClass(Product.class);
        verify(products).save(cover.capture());
        assertNull(cover.getValue().imageKey());
        assertEquals("https://img.example/1.jpg", cover.getValue().coverUrl());
    }

    @Test void removingTheLastLinkLeavesNoCoverAndDeletesNoFile() {
        UUID ownerId = randomUUID();
        Product product = owned(ownerId, true).toBuilder().coverUrl("https://img.example/0.jpg").build();
        when(products.findById(product.id())).thenReturn(Optional.of(product));
        ProductImage only = photo(product.id(), 0, null, "https://img.example/0.jpg");
        when(images.findByProductId(product.id())).thenReturn(List.of(only));
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));
        service.removePhoto(product.id(), only.id(), AppUser.builder().id(ownerId).role(Role.ADMIN).build());
        verifyNoInteractions(imageStore);
        ArgumentCaptor<Product> cover = ArgumentCaptor.forClass(Product.class);
        verify(products).save(cover.capture());
        assertNull(cover.getValue().coverUrl());
        assertNull(cover.getValue().thumbUrl());
    }

    @Test void aPhotoOfAnotherProductOrOfNobodyIsNotFoundAndOnlyTheSellerOrAnAdminRemovesOne() {
        UUID ownerId = randomUUID();
        Product product = owned(ownerId, true);
        when(images.findByProductId(product.id())).thenReturn(List.of(photo(product.id(), 0, "k0", null)));
        UUID missing = randomUUID();
        assertEquals("Photo " + missing + " of product " + product.id() + " does not exist.",
                assertThrows(NotFoundException.class, () -> service.removePhoto(product.id(), missing, AppUser.builder().id(ownerId).build())).getMessage());
        assertThrows(NotFoundException.class, () -> service.setCover(product.id(), missing, AppUser.builder().id(ownerId).build()));
        assertEquals("Only the seller or an admin can remove photos from this product.",
                assertThrows(ForbiddenException.class, () -> service.removePhoto(product.id(), missing, AppUser.builder().id(randomUUID()).build())).getMessage());
        assertEquals("Only the seller or an admin can change the photos of this product.",
                assertThrows(ForbiddenException.class, () -> service.setCover(product.id(), missing, AppUser.builder().id(randomUUID()).build())).getMessage());
        verify(images, never()).delete(any());
    }

    @Test void choosingTheCoverMovesThePhotoFirst() {
        UUID ownerId = randomUUID();
        Product product = owned(ownerId, true).toBuilder().imageKey("k0").build();
        when(products.findById(product.id())).thenReturn(Optional.of(product));
        ProductImage first = photo(product.id(), 0, "k0", null), second = photo(product.id(), 1, "k1", null);
        when(images.findByProductId(product.id())).thenReturn(List.of(first, second));
        when(images.save(any(ProductImage.class))).thenAnswer(call -> call.getArgument(0));
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));
        assertEquals("k1", service.setCover(product.id(), second.id(), AppUser.builder().id(ownerId).build()).imageKey());
        verify(images, times(2)).save(any(ProductImage.class));
    }

    @Test void anUpdateChangesTheFieldsThatAreSetAndClearsAnEmptyDescriptionOrSource() {
        UUID ownerId = randomUUID();
        Product product = owned(ownerId, true).toBuilder().name("Chair").price(new BigDecimal("1000")).description("Oak").color("#89b2c4").sourceUrl("https://a.example/1").build();
        when(products.findById(product.id())).thenReturn(Optional.of(product));
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));
        Product changed = service.update(product.id(), new ProductChange(null, "Garden", new BigDecimal("2500.6"), "", null, ""), AppUser.builder().id(ownerId).build());
        assertEquals("Chair", changed.name());
        assertEquals("Garden", changed.category());
        assertEquals(new BigDecimal("2501"), changed.price());
        assertNull(changed.description());
        assertEquals("#89b2c4", changed.color());
        assertNull(changed.sourceUrl());
        Product renamed = service.update(product.id(), new ProductChange("Stool", null, null, "Pine", "#284c60", "https://b.example/2"), AppUser.builder().id(randomUUID()).role(Role.ADMIN).build());
        assertEquals("Stool", renamed.name());
        assertEquals("Home", renamed.category());
        assertEquals("Pine", renamed.description());
        assertEquals("#284c60", renamed.color());
        assertEquals("https://b.example/2", renamed.sourceUrl());
        assertEquals("Only the seller or an admin can change this product.",
                assertThrows(ForbiddenException.class, () -> service.update(product.id(), new ProductChange("X", null, null, null, null, null), AppUser.builder().id(randomUUID()).build())).getMessage());
    }

    @Test void publishingWithLinksOnlyMakesTheFirstLinkTheCoverAndKeepsTheirOrder() {
        when(products.save(any(Product.class))).thenAnswer(call -> ((Product) call.getArgument(0)).toBuilder().id(randomUUID()).build());
        Product saved = service.publish(new ProductDraft(randomUUID(), "Chair", "Home", new BigDecimal("45000"), "#89b2c4", "Oak", "", null, List.of(), null,
                List.of("https://img.example/a.jpg", "https://img.example/b.jpg"), null, null));
        assertNull(saved.imageKey());
        assertEquals("https://img.example/a.jpg", saved.coverUrl());
        ArgumentCaptor<ProductImage> rows = ArgumentCaptor.forClass(ProductImage.class);
        verify(images, times(2)).save(rows.capture());
        assertEquals(List.of("https://img.example/a.jpg", "https://img.example/b.jpg"), rows.getAllValues().stream().map(ProductImage::externalUrl).toList());
        assertEquals(List.of(0, 1), rows.getAllValues().stream().map(ProductImage::position).toList());
    }

    @Test void publishingWithUploadsAndLinksPutsTheUploadsFirst() {
        Upload upload = new Upload("a.png", new byte[]{1});
        when(imageStore.save(upload)).thenReturn("k1");
        when(products.save(any(Product.class))).thenAnswer(call -> ((Product) call.getArgument(0)).toBuilder().id(randomUUID()).build());
        Product saved = service.publish(new ProductDraft(randomUUID(), "Chair", "Home", new BigDecimal("45000"), "#89b2c4", "Oak", "", null, List.of(upload), null,
                List.of("https://img.example/a.jpg"), null, null));
        assertEquals("k1", saved.imageKey());
        assertNull(saved.coverUrl());
        ArgumentCaptor<ProductImage> rows = ArgumentCaptor.forClass(ProductImage.class);
        verify(images, times(2)).save(rows.capture());
        assertEquals(1, rows.getAllValues().get(1).position());
        assertEquals("https://img.example/a.jpg", rows.getAllValues().get(1).externalUrl());
    }

    @Test void aSlugTakenBySameSellerGetsTheNextNumber() {
        UUID ownerId = randomUUID();
        when(products.existsByOwnerIdAndSlug(ownerId, "zine")).thenReturn(true);
        when(fileStore.save(any(Upload.class))).thenReturn("fileKey");
        when(products.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));
        assertEquals("zine-2", service.publish(draft(ownerId, List.of())).slug());
    }

    @Test void aProductIsFoundBySellerAndSlugWithTheVisibilityRulesOfGet() {
        UUID ownerId = randomUUID(), id = randomUUID();
        Product hidden = Product.builder().id(id).ownerId(ownerId).slug("zine").listed(false).build();
        when(products.findByOwnerIdAndSlug(ownerId, "zine")).thenReturn(java.util.Optional.of(hidden));
        when(products.findById(id)).thenReturn(java.util.Optional.of(hidden));
        AppUser seller = AppUser.builder().id(ownerId).build();
        assertEquals(hidden, service.getBySlug(ownerId, "zine", seller));
        assertThrows(NotFoundException.class, () -> service.getBySlug(ownerId, "zine", null));
        when(products.findByOwnerIdAndSlug(ownerId, "gone")).thenReturn(java.util.Optional.empty());
        assertEquals("Product gone does not exist.", assertThrows(NotFoundException.class, () -> service.getBySlug(ownerId, "gone", seller)).getMessage());
    }

    @Test void productsWithoutSlugGetOneAndTheOthersAreKept() {
        UUID ownerId = randomUUID();
        Product old = Product.builder().id(randomUUID()).ownerId(ownerId).name("Ceramic Mug").build();
        Product done = Product.builder().id(randomUUID()).ownerId(ownerId).name("Zine").slug("zine").build();
        when(products.findAll()).thenReturn(List.of(old, done));
        service.fillMissingSlugs();
        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(products).save(saved.capture());
        assertEquals(old.id(), saved.getValue().id());
        assertEquals("ceramic-mug", saved.getValue().slug());
    }

    private ProductDraft videoDraft(UUID ownerId, Upload video, String link) {
        return new ProductDraft(ownerId, "Chair", "Home", new BigDecimal("45000"), "#89b2c4", "Oak", "", null, List.of(), null, List.of(), video, link);
    }

    @Test void publishKeepsAnUploadedVideoOrALinkOnTheProduct() {
        UUID ownerId = randomUUID();
        Upload video = new Upload("v.mp4", new byte[]{1});
        when(videoStore.save(video)).thenReturn("vk1");
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));
        Product uploaded = service.publish(videoDraft(ownerId, video, null));
        assertEquals("vk1", uploaded.videoKey());
        assertNull(uploaded.videoUrl());
        Product linked = service.publish(videoDraft(ownerId, null, "https://youtu.be/dQw4w9WgXcQ"));
        assertNull(linked.videoKey());
        assertEquals("https://youtu.be/dQw4w9WgXcQ", linked.videoUrl());
    }

    @Test void publishDeletesTheStoredVideoWhenTheFileIsRejectedAndThePhotosWhenTheVideoIs() {
        Upload video = new Upload("v.mp4", new byte[]{1}), photo = new Upload("a.png", new byte[]{1});
        when(videoStore.save(video)).thenReturn("vk1");
        when(fileStore.save(any(Upload.class))).thenThrow(new BadRequestException("no file"));
        assertThrows(BadRequestException.class, () -> service.publish(new ProductDraft(randomUUID(), "Zine", "Print", BigDecimal.TEN, "#89b2c4", "", "", new Upload("z.zip", new byte[]{1}), List.of(), null, List.of(), video, null)));
        verify(videoStore).delete("vk1");
        Upload bad = new Upload("v.avi", new byte[]{1});
        when(imageStore.save(photo)).thenReturn("k1");
        when(videoStore.save(bad)).thenThrow(new BadRequestException("Upload an MP4 or WebM video."));
        assertThrows(BadRequestException.class, () -> service.publish(new ProductDraft(randomUUID(), "Zine", "Print", BigDecimal.TEN, "#89b2c4", "", "", null, List.of(photo), null, List.of(), bad, null)));
        verify(imageStore).delete("k1");
        verify(videoStore).delete(null);
        verify(products, never()).save(any());
    }

    @Test void theSellerReplacesTheVideoWithAnUploadOrALinkAndTheOldUploadIsDeleted() {
        UUID ownerId = randomUUID();
        AppUser seller = AppUser.builder().id(ownerId).build();
        Product product = owned(ownerId, true).toBuilder().videoKey("old").build();
        when(products.findById(product.id())).thenReturn(Optional.of(product));
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));
        Upload video = new Upload("v.mp4", new byte[]{1});
        when(videoStore.save(video)).thenReturn("new");
        Product uploaded = service.setVideoUpload(product.id(), video, seller);
        assertEquals("new", uploaded.videoKey());
        assertNull(uploaded.videoUrl());
        Product linked = service.setVideoLink(product.id(), "https://youtu.be/dQw4w9WgXcQ", seller);
        assertNull(linked.videoKey());
        assertEquals("https://youtu.be/dQw4w9WgXcQ", linked.videoUrl());
        verify(videoStore, times(2)).delete("old");
    }

    @Test void onlyTheSellerOrAnAdminSetsOrRemovesTheVideo() {
        UUID ownerId = randomUUID();
        Product product = owned(ownerId, true).toBuilder().videoUrl("https://youtu.be/dQw4w9WgXcQ").build();
        when(products.findById(product.id())).thenReturn(Optional.of(product));
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));
        AppUser stranger = AppUser.builder().id(randomUUID()).build();
        assertEquals("Only the seller or an admin can add a video to this product.",
                assertThrows(ForbiddenException.class, () -> service.setVideoLink(product.id(), "https://youtu.be/dQw4w9WgXcQ", stranger)).getMessage());
        assertThrows(ForbiddenException.class, () -> service.setVideoUpload(product.id(), new Upload("v.mp4", new byte[]{1}), stranger));
        assertEquals("Only the seller or an admin can remove the video of this product.",
                assertThrows(ForbiddenException.class, () -> service.removeVideo(product.id(), stranger)).getMessage());
        assertDoesNotThrow(() -> service.removeVideo(product.id(), admin()));
    }

    @Test void removingTheVideoDeletesItsUploadAndReturnsTheProductAsItWas() {
        UUID ownerId = randomUUID();
        Product product = owned(ownerId, true).toBuilder().videoKey("vk").build();
        when(products.findById(product.id())).thenReturn(Optional.of(product));
        when(products.save(any(Product.class))).thenAnswer(call -> call.getArgument(0));
        assertSame(product, service.removeVideo(product.id(), AppUser.builder().id(ownerId).build()));
        ArgumentCaptor<Product> saved = ArgumentCaptor.forClass(Product.class);
        verify(products).save(saved.capture());
        assertNull(saved.getValue().videoKey());
        assertNull(saved.getValue().videoUrl());
        verify(videoStore).delete("vk");
        Product bare = owned(ownerId, true);
        assertEquals("Product " + bare.id() + " has no video.", assertThrows(NotFoundException.class, () -> service.removeVideo(bare.id(), AppUser.builder().id(ownerId).build())).getMessage());
    }

    @Test void deletingAProductDeletesItsVideoUpload() {
        AppUser seller = AppUser.builder().id(randomUUID()).build();
        Product product = product("Home").toBuilder().ownerId(seller.id()).videoKey("vk").build();
        when(products.findById(product.id())).thenReturn(Optional.of(product));
        service.delete(product.id(), seller);
        verify(videoStore).delete("vk");
    }
}

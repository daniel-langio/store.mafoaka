package com.mafoaka.store.service.product;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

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
    private final ProductService service = new ProductService(products, images, cartItems, favorites, imageStore, fileStore, 30);

    private Product product(String category) { return Product.builder().id(randomUUID()).category(category).build(); }

    @Test void listsEverythingADigitalCategoryOrACategory() {
        List<Product> all = List.of(product("Home")), digital = List.of(product("Zine")), fashion = List.of(product("Fashion"));
        when(products.findAll()).thenReturn(all);
        when(products.findDigital()).thenReturn(digital);
        when(products.findByCategory("Fashion")).thenReturn(fashion);
        assertEquals(all, service.list(null));
        assertEquals(all, service.list(" "));
        assertEquals(digital, service.list("DIGITAL"));
        assertEquals(fashion, service.list("Fashion"));
    }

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
        return new ProductDraft(ownerId, "Zine", "Print", new BigDecimal("1500.4"), "#89b2c4", "", "Thanks", new Upload("C:\\docs\\my zine!.pdf", new byte[]{1}), photos, null);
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
        assertEquals("Thanks", saved.delivery());
        assertEquals("k1", saved.imageKey());
        assertEquals("fileKey", saved.fileKey());
        assertEquals("my zine_.pdf", saved.fileName());
        ArgumentCaptor<ProductImage> photos = ArgumentCaptor.forClass(ProductImage.class);
        verify(images, times(2)).save(photos.capture());
        assertEquals("k2", photos.getAllValues().get(1).imageKey());
        assertEquals(1, photos.getAllValues().get(1).position());
        assertEquals(saved.id(), photos.getAllValues().get(1).productId());
    }

    @Test void publishWithoutPhotosKeepsTheCoverEmptyAndShortensALongFileName() {
        when(fileStore.save(any(Upload.class))).thenReturn("fileKey");
        when(products.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));
        ProductDraft longName = new ProductDraft(randomUUID(), "Zine", "Print", BigDecimal.TEN, "#89b2c4", "text", null, new Upload("x".repeat(200) + ".zip", new byte[]{1}), List.of(), null);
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

    @Test void listsAPageFilteringByCategoryOwnerAndTheDigitalFlag() {
        UUID ownerId = randomUUID();
        List<Product> page = List.of(product("Home"));
        when(products.findPage("Home", false, ownerId, "lamp", false, 2, 10)).thenReturn(page);
        when(products.findPage(null, true, null, null, false, 1, 20)).thenReturn(page);
        when(products.findPage(null, false, null, null, false, 1, 20)).thenReturn(page);
        assertEquals(page, service.list("Home", ownerId, " lamp ", null, 2, 10));
        assertEquals(page, service.list("Digital", null, "", null, 1, 20));
        assertEquals(page, service.list(" ", null, " ", null, 1, 20));
        assertEquals(page, service.list(null, null, null, null, 1, 20));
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
        when(products.findAll()).thenReturn(List.of(shown, hidden));
        when(products.findByCategory("Home")).thenReturn(List.of(shown, hidden));
        when(products.findDigital()).thenReturn(List.of(hidden));
        assertEquals(List.of(shown), service.list(null));
        assertEquals(List.of(shown), service.list("Home"));
        assertEquals(List.of(), service.list("digital"));
        when(products.findAllById(List.of(shown.id(), hidden.id()))).thenReturn(List.of(shown, hidden));
        assertEquals(List.of(shown), service.findAllById(List.of(shown.id(), hidden.id())));
        Product current = product("Home");
        when(products.findByCategory("Home")).thenReturn(List.of(current, shown, hidden));
        assertEquals(List.of(shown), service.similar(current));
    }

    @Test void aPageIncludesUnlistedProductsOnlyForTheirSellerOrAnAdmin() {
        UUID ownerId = randomUUID();
        AppUser seller = AppUser.builder().id(ownerId).build();
        List<Product> page = List.of(product("Home"));
        when(products.findPage(null, false, ownerId, null, true, 1, 20)).thenReturn(page);
        when(products.findPage(null, false, ownerId, null, false, 1, 20)).thenReturn(List.of());
        assertEquals(page, service.list(null, ownerId, null, seller, 1, 20));
        assertEquals(page, service.list(null, ownerId, null, admin(), 1, 20));
        assertEquals(List.of(), service.list(null, ownerId, null, AppUser.builder().id(randomUUID()).build(), 1, 20));
        assertEquals(List.of(), service.list(null, ownerId, null, null, 1, 20));
        when(products.findPage(null, false, null, null, false, 1, 20)).thenReturn(List.of());
        assertEquals(List.of(), service.list(null, null, null, admin(), 1, 20));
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
        Product saved = service.publish(new ProductDraft(randomUUID(), "Chair", "Home", new BigDecimal("45000"), "#89b2c4", "Oak", "", null, List.of(), null));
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
        assertEquals(source, service.publish(new ProductDraft(randomUUID(), "Chair", "Home", new BigDecimal("45000"), "#89b2c4", "Oak", "", null, List.of(), source)).sourceUrl());
        assertNull(service.publish(new ProductDraft(randomUUID(), "Chair", "Home", new BigDecimal("45000"), "#89b2c4", "Oak", "", null, List.of(), "")).sourceUrl());
    }
}

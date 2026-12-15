package com.mafoaka.store.service.product;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.product.Product;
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
    private final ProductService service = new ProductService(products, images, cartItems, favorites, imageStore, fileStore);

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
        return new ProductDraft(ownerId, "Zine", "Print", new BigDecimal("1500.4"), "#89b2c4", "", "Thanks", new Upload("C:\\docs\\my zine!.pdf", new byte[]{1}), photos);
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
        ProductDraft longName = new ProductDraft(randomUUID(), "Zine", "Print", BigDecimal.TEN, "#89b2c4", "text", null, new Upload("x".repeat(200) + ".zip", new byte[]{1}), List.of());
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
        assertEquals(page, service.list("Home", ownerId, " lamp ", 2, 10));
        assertEquals(page, service.list("Digital", null, "", 1, 20));
        assertEquals(page, service.list(" ", null, " ", 1, 20));
        assertEquals(page, service.list(null, null, null, 1, 20));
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
}

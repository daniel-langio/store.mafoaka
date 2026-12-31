package com.mafoaka.store.endpoint.rest;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.mafoaka.store.endpoint.rest.mapper.DownloadResponseMapper;
import com.mafoaka.store.endpoint.rest.mapper.ProductMapper;
import com.mafoaka.store.endpoint.rest.mapper.SiteSettingsMapper;
import com.mafoaka.store.endpoint.rest.model.product.CreateProduct;
import com.mafoaka.store.endpoint.rest.model.site.SiteSettings;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.model.order.DownloadContent;
import com.mafoaka.store.model.product.ProductDraft;
import com.mafoaka.store.service.order.DownloadService;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.web.multipart.MultipartFile;

class MappersTest {
    private final ProductMapper productMapper = new ProductMapper();

    private MultipartFile file(String name, byte[] bytes, boolean empty) throws IOException {
        MultipartFile file = mock(MultipartFile.class);
        when(file.isEmpty()).thenReturn(empty);
        when(file.getOriginalFilename()).thenReturn(name);
        when(file.getBytes()).thenReturn(bytes);
        return file;
    }

    @Test void mapsAProductRequestToADraftWithTrimmedTextAndNonEmptyPhotos() throws Exception {
        UUID ownerId = randomUUID();
        var request = new CreateProduct(" Zine ", " Print ", new BigDecimal("500"), "#89b2c4", " d ", null, file("z.zip", new byte[]{9}, false),
                List.of(file("a.png", new byte[]{1}, false), file("b.png", new byte[0], true)), null, null, null, null, null);
        ProductDraft draft = productMapper.toDomain(request, ownerId);
        assertEquals(ownerId, draft.ownerId());
        assertEquals("Zine", draft.name());
        assertEquals("Print", draft.category());
        assertEquals("d", draft.description());
        assertEquals("", draft.deliveryText());
        assertEquals("z.zip", draft.file().fileName());
        assertEquals(1, draft.photos().size());
        assertEquals("a.png", draft.photos().get(0).fileName());
    }

    @Test void mapsAMissingFileAndMissingPhotos() {
        ProductDraft draft = productMapper.toDomain(new CreateProduct("Zine", "Print", BigDecimal.TEN, "#89b2c4", null, null, null, null, null, null, null, null, null), randomUUID());
        assertNull(draft.file());
        assertTrue(draft.photos().isEmpty());
    }

    @Test void mapsAnEmptyFilePartToNoFile() {
        MultipartFile empty = mock(MultipartFile.class);
        when(empty.isEmpty()).thenReturn(true);
        assertNull(productMapper.toDomain(new CreateProduct("Zine", "Print", BigDecimal.TEN, "#89b2c4", null, null, empty, null, null, null, false, null, null), randomUUID()).file());
    }

    @Test void reportsAnUnreadableUploadAsBadRequest() throws Exception {
        MultipartFile broken = mock(MultipartFile.class);
        when(broken.getBytes()).thenThrow(new IOException("x"));
        var request = new CreateProduct("Zine", "Print", BigDecimal.TEN, "#89b2c4", null, null, broken, null, null, null, null, null, null);
        assertThrows(BadRequestException.class, () -> productMapper.toDomain(request, randomUUID()));
    }

    @Test void mapsSiteSettingsToTheDomain() {
        UUID heroProductId = randomUUID();
        var mapper = new SiteSettingsMapper();
        var showcase = mapper.toDomain(new SiteSettings(true, " bar ", "product", " Title ", " sub ", heroProductId));
        assertTrue(showcase.heroProduct());
        assertEquals("bar", showcase.barText());
        assertEquals("Title", showcase.heroTitle());
        assertEquals("sub", showcase.heroSubtitle());
        assertEquals(heroProductId, showcase.heroProductId());
        var text = mapper.toDomain(new SiteSettings(false, null, "text", "Title", null, heroProductId));
        assertFalse(text.heroProduct());
        assertEquals("", text.barText());
        assertEquals("", text.heroSubtitle());
        assertNull(text.heroProductId());
    }

    @Test void buildsADownloadResponseThatStreamsThroughTheService() throws Exception {
        DownloadService downloads = mock(DownloadService.class);
        var content = new DownloadContent("a b.zip", new ByteArrayInputStream(new byte[0]), "r");
        var response = new DownloadResponseMapper(downloads).toResponse(content);
        assertTrue(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION).contains("a b.zip"));
        assertEquals("no-store", response.getHeaders().getCacheControl());
        var out = new ByteArrayOutputStream();
        response.getBody().writeTo(out);
        verify(downloads).write(content, out);
    }

    @Test void mapsAProductToTheRestModelWithRoundedPriceAndPhotoUrls() {
        UUID id = randomUUID(), ownerId = randomUUID();
        var product = com.mafoaka.store.model.product.Product.builder().id(id).name("Zine").price(new BigDecimal("1500.50")).ownerId(ownerId).fileName("z.zip").digital(true).build();
        var rest = productMapper.toRest(product, List.of(com.mafoaka.store.model.product.ProductImage.builder().imageKey("k").build()));
        assertEquals(id, rest.id());
        assertEquals(1501L, rest.price());
        assertEquals(ownerId, rest.ownerId());
        assertEquals("/v1/images/k/full", rest.photos().get(0).fullUrl());
        assertEquals("k", rest.photos().get(0).imageKey());
    }

    @Test void buildsAnImageResponseCachedForAYear() {
        var response = new com.mafoaka.store.endpoint.rest.mapper.ImageResponseMapper().toResponse(new byte[]{1});
        assertEquals("image/jpeg", response.getHeaders().getContentType().toString());
        assertTrue(response.getHeaders().getCacheControl().contains("immutable"));
    }

    @Test void mapsCartLinesAndFavoritesToTheRestModels() {
        var product = new com.mafoaka.store.endpoint.rest.model.product.Product(randomUUID(), "Zine", "Print", null, 1500, true, "#89b2c4", null, List.of(), null, true, null, null);
        var line = new com.mafoaka.store.model.cart.CartLine(com.mafoaka.store.model.product.Product.builder().price(new BigDecimal("1500")).build(), 2);
        var item = new com.mafoaka.store.endpoint.rest.mapper.CartMapper().toRest(line, product);
        assertEquals(product.id(), item.productId());
        assertEquals(2, item.quantity());
        assertEquals(3000L, item.subtotal());
        var favorite = new com.mafoaka.store.endpoint.rest.mapper.FavoriteMapper().toRest(product);
        assertEquals(product.id(), favorite.productId());
        assertSame(product, favorite.product());
    }

    @Test void mapsAnOrderHidingTheDeliveryUntilItIsPaid() {
        var mapper = new com.mafoaka.store.endpoint.rest.mapper.OrderMapper();
        var pending = com.mafoaka.store.model.order.OrderRecord.builder().id(randomUUID()).total(new BigDecimal("2500.4")).customerName("Hery").email("h@x.io")
                .payUrl("https://pay").deliveryText("secret").build();
        var paid = pending.toBuilder().status(com.mafoaka.store.model.order.OrderStatus.PAID).build();
        assertEquals("PENDING", mapper.toRest(pending).status());
        assertNull(mapper.toRest(pending).deliveryText());
        assertEquals(2500L, mapper.toRest(pending).total());
        assertEquals("https://pay", mapper.toRest(pending).payUrl());
        assertEquals("secret", mapper.toRest(paid).deliveryText());
        assertEquals("PAID", mapper.toRest(paid).status());
    }

    @Test void mapsADownloadToItsV1Url() {
        var download = com.mafoaka.store.model.order.Download.builder().token("abc").productName("Zine").fileName("z.zip").used(true).build();
        var rest = new com.mafoaka.store.endpoint.rest.mapper.OrderMapper().toRest(download);
        assertEquals("/v1/downloads/abc", rest.url());
        assertEquals("Zine", rest.productName());
        assertTrue(rest.used());
    }

    @Test void parsesAPaymentNotificationOrRefusesInvalidJson() {
        var mapper = new com.mafoaka.store.endpoint.rest.mapper.PaymentNotificationMapper();
        UUID reference = randomUUID();
        var parsed = mapper.toRest(("{\"merchantPaymentReference\":\"" + reference + "\",\"notificationToken\":\"tok\",\"paymentStatus\":\"SUCCESS\"}").getBytes());
        assertEquals(reference, parsed.merchantPaymentReference());
        assertEquals("tok", parsed.notificationToken());
        assertEquals(com.mafoaka.store.model.order.PaymentStatus.SUCCESS, parsed.paymentStatus());
        assertThrows(BadRequestException.class, () -> mapper.toRest("not json".getBytes()));
        assertThrows(BadRequestException.class, () -> mapper.toRest("{\"paymentStatus\":\"WEIRD\"}".getBytes()));
    }

    @Test void mapsSiteSettingsToTheRestModel() {
        UUID heroProductId = randomUUID();
        var mapper = new SiteSettingsMapper();
        var showcase = mapper.toRest(com.mafoaka.store.model.site.SiteSettings.builder().heroProduct(true).heroProductId(heroProductId).heroTitle("T").build());
        assertEquals("product", showcase.heroMode());
        assertEquals(heroProductId, showcase.heroProductId());
        assertEquals("T", showcase.heroTitle());
        var text = mapper.toRest(com.mafoaka.store.model.site.SiteSettings.builder().build());
        assertEquals("text", text.heroMode());
        assertTrue(text.barEnabled());
        assertEquals("none", mapper.toRest(com.mafoaka.store.model.site.SiteSettings.builder().heroEnabled(false).build()).heroMode());
        assertFalse(mapper.toDomain(new SiteSettings(true, null, "none", "Title", null, null)).heroEnabled());
    }

    @Test void mapsAUserWithoutItsEmailOrPassword() {
        UUID id = randomUUID();
        var rest = new com.mafoaka.store.endpoint.rest.mapper.UserMapper().toRest(com.mafoaka.store.model.user.AppUser.builder().id(id).displayName("Hery")
                .email("h@x.io").passwordHash("hash").role(com.mafoaka.store.model.user.Role.ADMIN).build());
        assertEquals(id, rest.id());
        assertEquals("Hery", rest.displayName());
        assertEquals("ADMIN", rest.role());
    }

    @Test void theSourceUrlGoesFromTheRequestToTheDraftAndFromTheProductToItsRestModel() {
        String source = "https://www.facebook.com/ateliervola/posts/1001";
        assertEquals(source, productMapper.toDomain(new CreateProduct("Zine", "Print", BigDecimal.TEN, "#89b2c4", null, null, null, null, " " + source + " ", null, null, null, null), randomUUID()).sourceUrl());
        assertEquals("", productMapper.toDomain(new CreateProduct("Zine", "Print", BigDecimal.TEN, "#89b2c4", null, null, null, null, null, null, null, null, null), randomUUID()).sourceUrl());
        var product = com.mafoaka.store.model.product.Product.builder().id(randomUUID()).price(BigDecimal.TEN).sourceUrl(source).build();
        assertEquals(source, productMapper.toRest(product, List.of()).sourceUrl());
        assertNull(productMapper.toRest(product.toBuilder().sourceUrl(null).build(), List.of()).sourceUrl());
    }

    @Test void anUpdateRequestIsTrimmedAndAPhotoShowsItsLinkOrItsRoutes() {
        assertEquals(new com.mafoaka.store.model.product.ProductChange("Stool", null, BigDecimal.TEN, "", null, "https://a.example"),
                productMapper.toDomain(new com.mafoaka.store.endpoint.rest.model.product.UpdateProduct(" Stool ", null, BigDecimal.TEN, " ", null, " https://a.example ")));
        UUID id = randomUUID();
        assertEquals(new com.mafoaka.store.endpoint.rest.model.product.Photo(id, null, "https://x.example/a.jpg", "https://x.example/a.jpg", "https://x.example/a.jpg"),
                productMapper.toRest(com.mafoaka.store.model.product.ProductImage.builder().id(id).externalUrl("https://x.example/a.jpg").build()));
        assertEquals(new com.mafoaka.store.endpoint.rest.model.product.Photo(id, "k", null, "/v1/images/k/thumb", "/v1/images/k/full"),
                productMapper.toRest(com.mafoaka.store.model.product.ProductImage.builder().id(id).imageKey("k").build()));
    }

    @Test void mapsTheVideoOfARequestToTheDraftAndSkipsAnEmptyOne() throws Exception {
        MultipartFile video = file("v.mp4", new byte[]{1}, false), empty = file("e.mp4", new byte[0], true);
        ProductDraft uploaded = productMapper.toDomain(new CreateProduct("Zine", "Print", BigDecimal.TEN, "#89b2c4", null, null, null, null, null, null, null, video, null), randomUUID());
        assertEquals("v.mp4", uploaded.video().fileName());
        assertEquals("", uploaded.videoLink());
        ProductDraft linked = productMapper.toDomain(new CreateProduct("Zine", "Print", BigDecimal.TEN, "#89b2c4", null, null, null, null, null, null, null, empty, " https://youtu.be/dQw4w9WgXcQ "), randomUUID());
        assertNull(linked.video());
        assertEquals("https://youtu.be/dQw4w9WgXcQ", linked.videoLink());
    }

    @Test void mapsAVideoToTheRestModelAndAStoredVideoToAResponse() throws Exception {
        var mapper = new com.mafoaka.store.endpoint.rest.mapper.VideoMapper();
        var removedAt = java.time.Instant.parse("2026-12-31T10:00:00Z");
        var rest = mapper.toRest(new com.mafoaka.store.model.video.Video(com.mafoaka.store.model.video.VideoKind.YOUTUBE, "https://e/x"), removedAt);
        assertEquals("youtube", rest.kind());
        assertEquals("https://e/x", rest.src());
        assertEquals(removedAt, rest.deletedAt());
        var response = mapper.toResponse(new com.mafoaka.store.model.video.StoredVideo(new byte[]{1, 2}, "video/mp4"));
        assertEquals("video/mp4", response.getHeaders().getContentType().toString());
        assertEquals("max-age=31536000, public, immutable", response.getHeaders().getCacheControl());
        assertEquals(2, response.getBody().contentLength());
    }
}

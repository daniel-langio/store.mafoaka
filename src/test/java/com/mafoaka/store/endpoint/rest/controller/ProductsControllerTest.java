package com.mafoaka.store.endpoint.rest.controller;

import com.mafoaka.store.service.video.VideoResolver;
import static java.util.UUID.randomUUID;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.validator.product.CriteriaValidator;
import com.mafoaka.store.endpoint.rest.mapper.CriterionMapper;
import com.mafoaka.store.model.product.ProductAttribute;
import com.mafoaka.store.model.product.Criterion;
import com.mafoaka.store.endpoint.rest.mapper.ProductMapper;
import com.mafoaka.store.endpoint.rest.validator.PageValidator;
import com.mafoaka.store.endpoint.rest.validator.product.CreateProductValidator;
import com.mafoaka.store.endpoint.rest.validator.product.UpdateProductValidator;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.product.ProductDraft;
import com.mafoaka.store.model.product.ProductImage;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.product.ProductService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

class ProductsControllerTest extends RestTestSupport {
    private final ProductService products = mock(ProductService.class);
    private final MockMvc mvc = mvc(new ProductsController(products, new ProductMapper(), new CreateProductValidator(new VideoResolver()), new UpdateProductValidator(new CreateProductValidator(new VideoResolver())), new PageValidator(), currentUser, new CriteriaValidator(), new CriterionMapper()));
    private final AppUser seller = AppUser.builder().id(randomUUID()).build();

    private Product product(UUID id) {
        return Product.builder().id(id).name("Zine").category("Print").price(new BigDecimal("1500.00")).digital(true).color("#89b2c4").fileName("z.zip").build();
    }

    @Test void listsAPageOfProductsWithTheirPhotos() throws Exception {
        UUID id = randomUUID(), ownerId = randomUUID();
        Product product = product(id);
        when(products.list(List.of(new Criterion(ProductAttribute.DIGITAL, "true", true), new Criterion(ProductAttribute.CATEGORY, "Print", false),
                new Criterion(ProductAttribute.SELLER, ownerId.toString(), false)), "zin", null, 2, 5)).thenReturn(List.of(product));
        when(products.gallery(product)).thenReturn(List.of(ProductImage.builder().imageKey("k1").build()));
        mvc.perform(get("/v1/products").param("page", "2").param("pageSize", "5").param("category", "Print").param("ownerId", ownerId.toString()).param("q", "zin").param("f", "-digital:true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id.toString())).andExpect(jsonPath("$[0].price").value(1500))
                .andExpect(jsonPath("$[0].photos[0].thumbUrl").value("/v1/images/k1/thumb")).andExpect(jsonPath("$[0].fileName").value("z.zip"));
    }

    @Test void listUsesTheDefaultPageAndRefusesAnInvalidOne() throws Exception {
        when(products.list(List.of(), null, null, 1, 20)).thenReturn(List.of());
        mvc.perform(get("/v1/products")).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/v1/products").param("page", "0")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("page must be at least 1."));
        mvc.perform(get("/v1/products").param("pageSize", "501")).andExpect(status().isBadRequest());
        mvc.perform(get("/v1/products").param("ownerId", "nope")).andExpect(status().isBadRequest());
        mvc.perform(get("/v1/products").param("f", "price:3")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Filter attribute \"price\" is unknown: use category, seller, digital or color."));
    }

    @Test void getsAProductOrAnErrorModelWhenItDoesNotExist() throws Exception {
        UUID id = randomUUID(), missing = randomUUID();
        when(products.get(id, null)).thenReturn(product(id));
        when(products.gallery(any(Product.class))).thenReturn(List.of());
        when(products.get(missing, null)).thenThrow(new NotFoundException("Product " + missing + " does not exist."));
        mvc.perform(get("/v1/products/" + id)).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Zine"));
        mvc.perform(get("/v1/products/" + missing)).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Product " + missing + " does not exist."));
    }

    @Test void anUnlistedProductIsReadByItsSellerWithItsFlag() throws Exception {
        UUID id = randomUUID();
        signIn(seller);
        Product unlisted = product(id).toBuilder().listed(false).build();
        when(products.get(id, seller)).thenReturn(unlisted);
        when(products.gallery(unlisted)).thenReturn(List.of());
        mvc.perform(get("/v1/products/" + id).principal(principal)).andExpect(status().isOk()).andExpect(jsonPath("$.listed").value(false));
    }

    @Test void publishesAProductAsTheSignedInUser() throws Exception {
        UUID id = randomUUID();
        signIn(seller);
        when(products.publish(any(ProductDraft.class))).thenReturn(product(id));
        when(products.gallery(any(Product.class))).thenReturn(List.of());
        mvc.perform(multipart("/v1/products").file(new MockMultipartFile("file", "z.zip", "application/zip", new byte[]{1}))
                .param("name", "Zine").param("category", "Print").param("price", "1500").param("color", "#89b2c4").principal(principal))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(id.toString()));
        ArgumentCaptor<ProductDraft> draft = ArgumentCaptor.forClass(ProductDraft.class);
        verify(products).publish(draft.capture());
        org.junit.jupiter.api.Assertions.assertEquals(seller.id(), draft.getValue().ownerId());
    }

    @Test void publishRefusesAGuestAndAnInvalidProduct() throws Exception {
        mvc.perform(multipart("/v1/products").param("name", "Zine")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        signIn(seller);
        mvc.perform(multipart("/v1/products").param("name", "").param("category", "Print").param("price", "1500").param("color", "#89b2c4").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Name must be 1-120 characters."));
        verify(products, never()).publish(any());
    }

    @Test void theSellerDeletesTheirProductAndGetsItBack() throws Exception {
        UUID id = randomUUID();
        signIn(seller);
        Product product = product(id);
        when(products.get(id)).thenReturn(product);
        when(products.gallery(product)).thenReturn(List.of());
        mvc.perform(delete("/v1/products/" + id).principal(principal)).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id.toString()));
        verify(products).delete(id, seller);
    }

    @Test void deleteRefusesAGuestAndAnotherSeller() throws Exception {
        UUID id = randomUUID();
        mvc.perform(delete("/v1/products/" + id)).andExpect(status().isUnauthorized());
        signIn(seller);
        when(products.get(id)).thenReturn(product(id));
        when(products.gallery(any(Product.class))).thenReturn(List.of());
        doThrow(new ForbiddenException("Only the seller or an admin can delete this product.")).when(products).delete(id, seller);
        mvc.perform(delete("/v1/products/" + id).principal(principal)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only the seller or an admin can delete this product."));
    }

    @Test void createsAProductFromJsonWithTheDefaultColorAndWithoutAFile() throws Exception {
        UUID id = randomUUID();
        signIn(seller);
        when(products.publish(any(ProductDraft.class))).thenReturn(product(id));
        when(products.gallery(any(Product.class))).thenReturn(List.of());
        mvc.perform(post("/v1/products").contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"name\":\" Chair \",\"category\":\"Home\",\"price\":45000,\"description\":\"Oak\"}").principal(principal))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(id.toString()));
        ArgumentCaptor<ProductDraft> draft = ArgumentCaptor.forClass(ProductDraft.class);
        verify(products).publish(draft.capture());
        org.junit.jupiter.api.Assertions.assertEquals(seller.id(), draft.getValue().ownerId());
        org.junit.jupiter.api.Assertions.assertEquals("Chair", draft.getValue().name());
        org.junit.jupiter.api.Assertions.assertEquals("#89b2c4", draft.getValue().color());
        org.junit.jupiter.api.Assertions.assertNull(draft.getValue().file());
        org.junit.jupiter.api.Assertions.assertEquals(List.of(), draft.getValue().photos());
    }

    @Test void theJsonCreateRefusesAGuestAndAnInvalidProduct() throws Exception {
        mvc.perform(post("/v1/products").contentType(org.springframework.http.MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        signIn(seller);
        mvc.perform(post("/v1/products").contentType(org.springframework.http.MediaType.APPLICATION_JSON).content("{\"name\":\"Chair\",\"category\":\"Home\",\"price\":5}").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Price must be between 300 and 100 000 000 Ar."));
        mvc.perform(post("/v1/products").contentType(org.springframework.http.MediaType.APPLICATION_JSON).content("{\"name\":\"Chair\",\"category\":\"Home\",\"price\":500,\"color\":\"red\"}").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Pick one of the colors."));
        mvc.perform(post("/v1/products").contentType(org.springframework.http.MediaType.APPLICATION_JSON).principal(principal)).andExpect(status().isBadRequest());
        verify(products, never()).publish(any());
    }

    @Test void addsAPhotoToAProductWith201() throws Exception {
        UUID id = randomUUID();
        signIn(seller);
        when(products.addPhoto(eq(id), any(com.mafoaka.store.model.product.Upload.class), eq(seller))).thenReturn(ProductImage.builder().imageKey("k9").build());
        mvc.perform(multipart("/v1/products/" + id + "/images").file(new MockMultipartFile("image", "a.png", "image/png", new byte[]{1})).principal(principal))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.imageKey").value("k9")).andExpect(jsonPath("$.thumbUrl").value("/v1/images/k9/thumb"))
                .andExpect(jsonPath("$.fullUrl").value("/v1/images/k9/full"));
    }

    @Test void theImageEndpointRefusesAGuestAMissingImageAndSomeoneWhoIsNotTheSeller() throws Exception {
        UUID id = randomUUID();
        mvc.perform(multipart("/v1/products/" + id + "/images").file(new MockMultipartFile("image", "a.png", "image/png", new byte[]{1}))).andExpect(status().isUnauthorized());
        signIn(seller);
        mvc.perform(multipart("/v1/products/" + id + "/images").principal(principal)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Attach the image as the part named image."));
        mvc.perform(multipart("/v1/products/" + id + "/images").file(new MockMultipartFile("image", "a.png", "image/png", new byte[0])).principal(principal)).andExpect(status().isBadRequest());
        when(products.addPhoto(eq(id), any(com.mafoaka.store.model.product.Upload.class), eq(seller))).thenThrow(new ForbiddenException("Only the seller or an admin can add photos to this product."));
        mvc.perform(multipart("/v1/products/" + id + "/images").file(new MockMultipartFile("image", "a.png", "image/png", new byte[]{1})).principal(principal))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("Only the seller or an admin can add photos to this product."));
    }

    @Test void theSourceUrlIsTakenFromJsonAndFromMultipartAndReturned() throws Exception {
        String source = "https://www.facebook.com/ateliervola/posts/1001";
        signIn(seller);
        when(products.publish(any(ProductDraft.class))).thenReturn(product(randomUUID()).toBuilder().sourceUrl(source).build());
        when(products.gallery(any(Product.class))).thenReturn(List.of());
        mvc.perform(post("/v1/products").contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Chair\",\"category\":\"Home\",\"price\":45000,\"sourceUrl\":\"" + source + "\"}").principal(principal))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.sourceUrl").value(source));
        mvc.perform(multipart("/v1/products").param("name", "Chair").param("category", "Home").param("price", "45000").param("color", "#89b2c4").param("sourceUrl", source).principal(principal))
                .andExpect(status().isCreated());
        ArgumentCaptor<ProductDraft> drafts = ArgumentCaptor.forClass(ProductDraft.class);
        verify(products, times(2)).publish(drafts.capture());
        org.junit.jupiter.api.Assertions.assertEquals(List.of(source, source), drafts.getAllValues().stream().map(ProductDraft::sourceUrl).toList());
    }

    @Test void aSourceUrlThatIsNotAWebAddressIsA400() throws Exception {
        signIn(seller);
        mvc.perform(post("/v1/products").contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Chair\",\"category\":\"Home\",\"price\":45000,\"sourceUrl\":\"javascript:alert(1)\"}").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Source URL must be an absolute http or https URL of at most 2048 characters."));
        verify(products, never()).publish(any());
    }

    @Test void addsAnImageLinkWithoutFetchingItAndShowsItAsThePhotoUrls() throws Exception {
        UUID id = randomUUID(), imageId = randomUUID();
        String link = "https://scontent.example.net/v/t39/chaise.jpg?oe=6789ABCD";
        signIn(seller);
        when(products.addPhotoLink(id, link, seller)).thenReturn(ProductImage.builder().id(imageId).externalUrl(link).build());
        mvc.perform(post("/v1/products/" + id + "/images").contentType(org.springframework.http.MediaType.APPLICATION_JSON).content("{\"url\":\" " + link + " \"}").principal(principal))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(imageId.toString())).andExpect(jsonPath("$.externalUrl").value(link))
                .andExpect(jsonPath("$.thumbUrl").value(link)).andExpect(jsonPath("$.fullUrl").value(link)).andExpect(jsonPath("$.imageKey").doesNotExist());
    }

    @Test void anImageLinkMustBeAnAbsoluteHttpsUrl() throws Exception {
        UUID id = randomUUID();
        mvc.perform(post("/v1/products/" + id + "/images").contentType(org.springframework.http.MediaType.APPLICATION_JSON).content("{\"url\":\"https://x.example/a.jpg\"}"))
                .andExpect(status().isUnauthorized());
        signIn(seller);
        for (String body : new String[]{"{\"url\":\"http://x.example/a.jpg\"}", "{\"url\":\"/a.jpg\"}", "{}", "{\"url\":\"javascript:alert(1)\"}"})
            mvc.perform(post("/v1/products/" + id + "/images").contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(body).principal(principal))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("An image link must be an absolute https URL of at most 2048 characters."));
        verify(products, never()).addPhotoLink(any(), any(), any());
    }

    @Test void removesAPhotoAndReturnsIt() throws Exception {
        UUID id = randomUUID(), imageId = randomUUID();
        signIn(seller);
        when(products.removePhoto(id, imageId, seller)).thenReturn(ProductImage.builder().id(imageId).imageKey("k1").build());
        mvc.perform(delete("/v1/products/" + id + "/images/" + imageId).principal(principal)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(imageId.toString())).andExpect(jsonPath("$.thumbUrl").value("/v1/images/k1/thumb"));
        UUID other = randomUUID();
        when(products.removePhoto(id, other, seller)).thenThrow(new ForbiddenException("Only the seller or an admin can remove photos from this product."));
        mvc.perform(delete("/v1/products/" + id + "/images/" + other).principal(principal)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only the seller or an admin can remove photos from this product."));
        mvc.perform(delete("/v1/products/" + id + "/images/" + imageId)).andExpect(status().isUnauthorized());
    }

    @Test void patchChangesTheFieldsThatAreSent() throws Exception {
        UUID id = randomUUID();
        signIn(seller);
        when(products.update(eq(id), any(com.mafoaka.store.model.product.ProductChange.class), eq(seller))).thenReturn(product(id));
        when(products.gallery(any(Product.class))).thenReturn(List.of());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/v1/products/" + id).contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"name\":\" Stool \",\"price\":2500,\"sourceUrl\":\"\"}").principal(principal)).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id.toString()));
        ArgumentCaptor<com.mafoaka.store.model.product.ProductChange> change = ArgumentCaptor.forClass(com.mafoaka.store.model.product.ProductChange.class);
        verify(products).update(eq(id), change.capture(), eq(seller));
        org.junit.jupiter.api.Assertions.assertEquals(new com.mafoaka.store.model.product.ProductChange("Stool", null, new BigDecimal("2500"), null, null, ""), change.getValue());
    }

    @Test void patchRefusesAGuestAnInvalidFieldAndSomeoneWhoIsNotTheSeller() throws Exception {
        UUID id = randomUUID();
        var patch = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/v1/products/" + id).contentType(org.springframework.http.MediaType.APPLICATION_JSON);
        mvc.perform(patch.content("{\"name\":\"X\"}")).andExpect(status().isUnauthorized());
        signIn(seller);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/v1/products/" + id).contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"price\":5}").principal(principal)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Price must be between 300 and 100 000 000 Ar."));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/v1/products/" + id).contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .principal(principal)).andExpect(status().isBadRequest());
        when(products.update(eq(id), any(com.mafoaka.store.model.product.ProductChange.class), eq(seller))).thenThrow(new ForbiddenException("Only the seller or an admin can change this product."));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/v1/products/" + id).contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Stool\"}").principal(principal)).andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("Only the seller or an admin can change this product."));
    }

    @Test void aJsonCreationCarriesImageLinksAndTheLimitCountsThemWithUploads() throws Exception {
        signIn(seller);
        when(products.publish(any(ProductDraft.class))).thenReturn(product(randomUUID()));
        when(products.gallery(any(Product.class))).thenReturn(List.of());
        mvc.perform(post("/v1/products").contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Chair\",\"category\":\"Home\",\"price\":45000,\"photoLinks\":[\"https://x.example/a.jpg\",\" \"]}").principal(principal))
                .andExpect(status().isCreated());
        ArgumentCaptor<ProductDraft> draft = ArgumentCaptor.forClass(ProductDraft.class);
        verify(products).publish(draft.capture());
        org.junit.jupiter.api.Assertions.assertEquals(List.of("https://x.example/a.jpg"), draft.getValue().photoLinks());
        mvc.perform(post("/v1/products").contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Chair\",\"category\":\"Home\",\"price\":45000,\"photoLinks\":[\"http://x.example/a.jpg\"]}").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("An image link must be an absolute https URL of at most 2048 characters."));
        String seven = "[" + String.join(",", java.util.Collections.nCopies(7, "\"https://x.example/a.jpg\"")) + "]";
        mvc.perform(post("/v1/products").contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Chair\",\"category\":\"Home\",\"price\":45000,\"photoLinks\":" + seven + "}").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("You can add up to 6 photos."));
    }
}

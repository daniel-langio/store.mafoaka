package com.mafoaka.store.endpoint.web;

import com.mafoaka.store.service.video.VideoResolver;
import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.mapper.ProductActionMapper;
import com.mafoaka.store.endpoint.rest.mapper.ProductMapper;
import com.mafoaka.store.endpoint.rest.validator.product.ProductActionsValidator;
import com.mafoaka.store.endpoint.rest.validator.product.UpdateProductValidator;
import com.mafoaka.store.endpoint.rest.validator.product.CreateProductValidator;
import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.product.ProductAction;
import com.mafoaka.store.model.product.ProductActionResult;
import com.mafoaka.store.model.product.ProductDraft;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.FavoriteService;
import com.mafoaka.store.service.product.ProductService;
import com.mafoaka.store.service.user.UserService;
import org.mockito.ArgumentCaptor;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

class AccountControllerTest extends WebTestSupport {
    private final ProductService products = mock(ProductService.class);
    private final UserService users = mock(UserService.class);
    private final FavoriteService favorites = mock(FavoriteService.class);
    private final MockMvc mvc = mvc(new AccountController(products, users, favorites, currentUser, new CreateProductValidator(new VideoResolver()), new ProductMapper(), new ProductActionsValidator(), new ProductActionMapper(), new UpdateProductValidator(new CreateProductValidator(new VideoResolver())), layout, new Paths(users, "https://store.test"), new VideoResolver()));
    private final AppUser me = AppUser.builder().id(randomUUID()).email("me@x.io").handle("me").build();

    /** A seller known by id and by handle; returns the path of their page. */
    private String seller(UUID ownerId) {
        String handle = "seller-" + ownerId.toString().substring(0, 8);
        AppUser owner = AppUser.builder().id(ownerId).handle(handle).build();
        when(users.findById(ownerId)).thenReturn(Optional.of(owner));
        when(users.findByHandle(handle)).thenReturn(Optional.of(owner));
        return "/u/" + handle;
    }

    @Test void profileListsMyProductsAndMyFavorites() throws Exception {
        signIn(me);
        UUID favoriteId = randomUUID();
        when(favorites.productIds(me.id())).thenReturn(Set.of(favoriteId));
        List<Product> favoriteProducts = List.of(Product.builder().build());
        when(products.findAllById(Set.of(favoriteId))).thenReturn(favoriteProducts);
        mvc.perform(get("/profile").principal(principal)).andExpect(content().string("view:profile")).andExpect(model().attribute("mine", true))
                .andExpect(model().attribute("favorites", favoriteProducts));
    }

    @Test void anotherUsersProfileHidesTheirFavorites() throws Exception {
        UUID ownerId = randomUUID();
        String ownerPath = seller(ownerId);
        mvc.perform(get(ownerPath)).andExpect(model().attribute("mine", false)).andExpect(model().attribute("favorites", List.of()))
                .andExpect(model().attribute("favIds", Set.of()));
        UUID missing = randomUUID();
        when(users.findById(missing)).thenReturn(Optional.empty());
        mvc.perform(get("/users/" + missing)).andExpect(status().isNotFound());
        when(users.findByHandle("nobody")).thenReturn(Optional.empty());
        mvc.perform(get("/u/nobody")).andExpect(status().isNotFound());
    }

    @Test void theOldUserUrlMovesPermanentlyToTheHandleKeepingTheQuery() throws Exception {
        UUID ownerId = randomUUID();
        String ownerPath = seller(ownerId);
        mvc.perform(get("/users/" + ownerId + "?tab=articles&q=a"))
                .andExpect(status().isMovedPermanently()).andExpect(header().string("Location", ownerPath + "?tab=articles&q=a"));
        mvc.perform(get("/users/" + ownerId)).andExpect(header().string("Location", ownerPath));
    }

    @Test void theUserPageDeclaresItsCanonicalUrl() throws Exception {
        String ownerPath = seller(randomUUID());
        mvc.perform(get(ownerPath)).andExpect(model().attribute("canonical", "https://store.test" + ownerPath));
    }

    @Test void searchingFiltersTheOwnersProductsAndKeepsTheQuery() throws Exception {
        UUID ownerId = randomUUID();
        List<Product> found = List.of(Product.builder().build());
        String ownerPath = seller(ownerId);
        when(products.findByOwnerId(ownerId, "zine", null)).thenReturn(found);
        when(products.archiveDays()).thenReturn(30);
        mvc.perform(get(ownerPath).param("q", " zine ")).andExpect(content().string("view:profile"))
                .andExpect(model().attribute("items", found)).andExpect(model().attribute("q", "zine")).andExpect(model().attribute("userPath", ownerPath))
                .andExpect(model().attribute("tab", "products")).andExpect(model().attribute("noun", "product")).andExpect(model().attribute("archiveDays", 30));
    }

    @Test void theHtmxSearchReturnsOnlyTheGridFragment() throws Exception {
        UUID ownerId = randomUUID();
        String ownerPath = seller(ownerId);
        mvc.perform(get(ownerPath).header("HX-Request", "true").param("q", "zine"))
                .andExpect(content().string("view:fragments :: userGrid(items=${items},oob=true)")).andExpect(model().attribute("mine", false));
        mvc.perform(get(ownerPath).header("HX-Request", "true").header("HX-History-Restore-Request", "true")).andExpect(content().string("view:profile"));
        signIn(me);
        when(products.findByOwnerId(me.id(), "", me)).thenReturn(List.of());
        mvc.perform(get("/profile").header("HX-Request", "true").principal(principal))
                .andExpect(content().string("view:fragments :: userGrid(items=${items},oob=true)")).andExpect(model().attribute("mine", true))
                .andExpect(model().attribute("userPath", "/profile"));
    }

    @Test void aTabSwitchReturnsThePanelFragmentWithAnHtmxRequestAndTheFullPageWithout() throws Exception {
        UUID ownerId = randomUUID();
        String ownerPath = seller(ownerId);
        mvc.perform(get(ownerPath).header("HX-Request", "true").header("HX-Target", "panel"))
                .andExpect(content().string("view:fragments :: userPanelSwap")).andExpect(model().attribute("tab", "products")).andExpect(model().attribute("favorites", List.of()));
        mvc.perform(get(ownerPath)).andExpect(content().string("view:profile"));
        mvc.perform(get(ownerPath).header("HX-Request", "true").header("HX-Target", "panel").header("HX-History-Restore-Request", "true"))
                .andExpect(content().string("view:profile"));
        mvc.perform(get(ownerPath).header("HX-Request", "true").header("HX-Target", "grid"))
                .andExpect(content().string("view:fragments :: userGrid(items=${items},oob=true)"));
        signIn(me);
        when(favorites.productIds(me.id())).thenReturn(Set.of());
        mvc.perform(get("/profile").header("HX-Request", "true").header("HX-Target", "panel").principal(principal))
                .andExpect(content().string("view:fragments :: userPanelSwap")).andExpect(model().attribute("mine", true));
    }

    @Test void aSellerOrAnAdminManagesTheProductsOfTheListButNobodyElse() throws Exception {
        UUID ownerId = randomUUID();
        String ownerPath = seller(ownerId);
        mvc.perform(get(ownerPath)).andExpect(model().attribute("manage", false));
        signIn(me);
        mvc.perform(get(ownerPath).principal(principal)).andExpect(model().attribute("manage", false));
        AppUser admin = AppUser.builder().id(randomUUID()).email("me@x.io").role(com.mafoaka.store.model.user.Role.ADMIN).build();
        signIn(admin);
        mvc.perform(get(ownerPath).principal(principal)).andExpect(model().attribute("manage", true));
        signIn(me);
        when(products.findByOwnerId(me.id(), "", me)).thenReturn(List.of());
        mvc.perform(get("/profile").principal(principal)).andExpect(model().attribute("manage", true));
    }

    @Test void aSelectionIsUnlistedAndTheHtmxCallGetsTheRefreshedGrid() throws Exception {
        signIn(me);
        UUID first = randomUUID(), second = randomUUID();
        when(users.findById(me.id())).thenReturn(Optional.of(me));
        when(products.apply(ProductAction.UNLIST, List.of(first, second), me)).thenReturn(List.of(
                new ProductActionResult(first, ProductAction.UNLIST, Product.builder().id(first).build(), null),
                new ProductActionResult(second, ProductAction.UNLIST, null, new ForbiddenException("Only the seller or an admin can unlist this product."))));
        mvc.perform(post("/products/actions").header("HX-Request", "true").param("action", "unlist").param("ids", first.toString(), second.toString())
                .param("ownerId", me.id().toString()).param("q", "zine").principal(principal))
                .andExpect(content().string("view:fragments :: userGrid(items=${items},oob=true)")).andExpect(model().attribute("error", "Only the seller or an admin can unlist this product."))
                .andExpect(model().attribute("q", "zine")).andExpect(model().attribute("userPath", "/profile"));
    }

    @Test void withoutJavascriptAnActionRedirectsBackToThePageKeepingTheQuery() throws Exception {
        signIn(me);
        UUID id = randomUUID(), ownerId = randomUUID();
        String ownerPath = seller(ownerId);
        mvc.perform(post("/products/actions").param("action", "relist").param("ids", id.toString()).param("ownerId", me.id().toString()).param("q", "a b").principal(principal))
                .andExpect(redirectedUrl("/profile?q=a%20b"));
        mvc.perform(post("/products/actions").param("action", "relist").param("ids", id.toString()).param("ownerId", ownerId.toString()).principal(principal))
                .andExpect(redirectedUrl(ownerPath));
        verify(products, times(2)).apply(ProductAction.RELIST, List.of(id), me);
    }

    @Test void anActionWithoutProductsOrWithAnUnknownActionIsRefused() throws Exception {
        signIn(me);
        mvc.perform(post("/products/actions").param("action", "unlist").param("ownerId", me.id().toString()).principal(principal)).andExpect(status().isBadRequest());
        mvc.perform(post("/products/actions").param("action", "explode").param("ids", randomUUID().toString()).param("ownerId", me.id().toString()).principal(principal)).andExpect(status().isBadRequest());
    }

    @Test void toggleFavoriteRendersTheHeart() throws Exception {
        UUID id = randomUUID();
        signIn(me);
        when(products.get(id)).thenReturn(Product.builder().id(id).build());
        when(favorites.toggle(me.id(), id)).thenReturn(true);
        mvc.perform(post("/favorites/" + id).principal(principal)).andExpect(model().attribute("isFav", true));
    }

    @Test void toggleFavoriteOfAnUnknownProductIsNotFound() throws Exception {
        UUID id = randomUUID();
        when(products.get(id)).thenThrow(new NotFoundException("none"));
        mvc.perform(post("/favorites/" + id)).andExpect(status().isNotFound());
    }

    @Test void theSellFormOffersTheColors() throws Exception {
        mvc.perform(get("/products/new")).andExpect(content().string("view:sell")).andExpect(model().attributeExists("colors"));
    }

    @Test void publishRedirectsToTheNewProduct() throws Exception {
        UUID id = randomUUID();
        signIn(me);
        when(products.publish(any(ProductDraft.class))).thenReturn(Product.builder().id(id).ownerId(me.id()).slug("zine").build());
        when(users.findById(me.id())).thenReturn(Optional.of(me));
        mvc.perform(multipart("/products").file(new MockMultipartFile("file", "z.zip", "application/zip", new byte[]{1}))
                .param("name", "Zine").param("category", "Print").param("price", "500").param("color", "#89b2c4").principal(principal))
                .andExpect(redirectedUrl("/u/me/zine"));
    }

    @Test void theSellFormSendsTheSourceAndKeepsItWhenTheFormComesBack() throws Exception {
        signIn(me);
        String source = "https://www.facebook.com/ateliervola/posts/1001";
        when(products.publish(any(ProductDraft.class))).thenReturn(Product.builder().id(randomUUID()).ownerId(me.id()).slug("zine").build());
        when(users.findById(me.id())).thenReturn(Optional.of(me));
        mvc.perform(multipart("/products").file(new MockMultipartFile("file", "z.zip", "application/zip", new byte[]{1}))
                .param("name", "Zine").param("category", "Print").param("price", "500").param("color", "#89b2c4").param("sourceUrl", source).principal(principal));
        ArgumentCaptor<ProductDraft> draft = ArgumentCaptor.forClass(ProductDraft.class);
        verify(products).publish(draft.capture());
        assertEquals(source, draft.getValue().sourceUrl());
        mvc.perform(multipart("/products").param("name", "Zine").param("category", "Print").param("price", "500").param("color", "#89b2c4").param("sourceUrl", " ftp://x ").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(model().attribute("error", "Source URL must be an absolute http or https URL of at most 2048 characters."))
                .andExpect(model().attribute("sourceUrl", "ftp://x"));
    }

    @Test void publishRendersTheFormAgainWithTheError() throws Exception {
        signIn(me);
        mvc.perform(multipart("/products").param("name", " Zine ").param("category", "Print").param("price", "5").param("color", "#89b2c4").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(content().string("view:sell")).andExpect(model().attribute("error", "Price must be between 300 and 100 000 000 Ar."))
                .andExpect(model().attribute("name", "Zine"));
        when(products.publish(any(ProductDraft.class))).thenThrow(new BadGatewayException("Could not store the file, try again later."));
        mvc.perform(multipart("/products").param("name", "Zine").param("category", "Print").param("price", "500").param("color", "#89b2c4").principal(principal))
                .andExpect(status().isBadGateway()).andExpect(model().attribute("error", "Could not store the file, try again later."));
    }

    @Test void deleteRedirectsToTheProfile() throws Exception {
        UUID id = randomUUID();
        signIn(me);
        mvc.perform(post("/products/" + id + "/delete").principal(principal)).andExpect(redirectedUrl("/profile"));
        verify(products).delete(id, me);
    }

    @Test void theSellerOpensTheEditorFilledWithTheProductAndItsPhotos() throws Exception {
        signIn(me);
        UUID id = randomUUID();
        Product product = Product.builder().id(id).ownerId(me.id()).name("Chair").category("Home").price(new BigDecimal("45000")).color("#89b2c4").sourceUrl("https://a.example/1").build();
        List<com.mafoaka.store.model.product.ProductImage> photos = List.of(com.mafoaka.store.model.product.ProductImage.builder().id(randomUUID()).externalUrl("https://x.example/a.jpg").build());
        when(products.getForChange(id, me)).thenReturn(product);
        when(products.gallery(product)).thenReturn(photos);
        mvc.perform(get("/products/" + id + "/edit").principal(principal)).andExpect(status().isOk()).andExpect(content().string("view:product-edit"))
                .andExpect(model().attribute("images", photos)).andExpect(model().attribute("name", "Chair")).andExpect(model().attribute("color", "#89b2c4"))
                .andExpect(model().attribute("sourceUrl", "https://a.example/1"));
    }

    @Test void someoneWhoIsNotTheSellerCannotOpenOrSaveTheEditor() throws Exception {
        signIn(me);
        UUID id = randomUUID();
        when(products.getForChange(id, me)).thenThrow(new ForbiddenException("Only the seller or an admin can change this product."));
        mvc.perform(get("/products/" + id + "/edit").principal(principal)).andExpect(status().isForbidden());
        mvc.perform(multipart("/products/" + id + "/edit").param("name", "X").param("category", "Home").param("price", "500").param("color", "#89b2c4").principal(principal))
                .andExpect(status().isForbidden());
        verify(products, never()).update(any(), any(), any());
    }

    @Test void savingTheEditorChangesTheFieldsAndAddsTheUploadsAndTheLinks() throws Exception {
        signIn(me);
        UUID id = randomUUID();
        when(products.getForChange(id, me)).thenReturn(Product.builder().id(id).ownerId(me.id()).build());
        when(products.update(eq(id), any(com.mafoaka.store.model.product.ProductChange.class), eq(me))).thenReturn(Product.builder().id(id).ownerId(me.id()).slug("stool").build());
        when(users.findById(me.id())).thenReturn(Optional.of(me));
        mvc.perform(multipart("/products/" + id + "/edit").file(new MockMultipartFile("photos", "a.png", "image/png", new byte[]{1}))
                .param("name", " Stool ").param("category", "Home").param("price", "2500").param("color", "#284c60").param("description", "Pine").param("sourceUrl", "")
                .param("photoLinks", "https://x.example/a.jpg\n\n https://x.example/b.jpg ").principal(principal))
                .andExpect(redirectedUrl("/u/me/stool"));
        ArgumentCaptor<com.mafoaka.store.model.product.ProductChange> change = ArgumentCaptor.forClass(com.mafoaka.store.model.product.ProductChange.class);
        verify(products).update(eq(id), change.capture(), eq(me));
        assertEquals(new com.mafoaka.store.model.product.ProductChange("Stool", "Home", new BigDecimal("2500"), "Pine", "#284c60", ""), change.getValue());
        verify(products).addPhoto(eq(id), any(com.mafoaka.store.model.product.Upload.class), eq(me));
        verify(products).addPhotoLink(id, "https://x.example/a.jpg", me);
        verify(products).addPhotoLink(id, "https://x.example/b.jpg", me);
    }

    @Test void anInvalidEditKeepsTheValuesAndChangesNothing() throws Exception {
        signIn(me);
        UUID id = randomUUID();
        Product product = Product.builder().id(id).ownerId(me.id()).build();
        when(products.getForChange(id, me)).thenReturn(product);
        mvc.perform(multipart("/products/" + id + "/edit").param("name", "Stool").param("category", "Home").param("price", "2500").param("color", "#284c60")
                .param("photoLinks", "http://x.example/a.jpg").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(content().string("view:product-edit"))
                .andExpect(model().attribute("error", "An image link must be an absolute https URL of at most 2048 characters.")).andExpect(model().attribute("photoLinks", "http://x.example/a.jpg"))
                .andExpect(model().attribute("name", "Stool"));
        mvc.perform(multipart("/products/" + id + "/edit").param("name", "Stool").param("category", "Home").param("color", "#284c60").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(model().attribute("error", "Price must be between 300 and 100 000 000 Ar."));
        verify(products, never()).update(any(), any(), any());
        verify(products, never()).addPhotoLink(any(), any(), any());
    }

    @Test void aPhotoIsRemovedOrMadeTheCoverFromTheEditor() throws Exception {
        signIn(me);
        UUID id = randomUUID(), imageId = randomUUID();
        mvc.perform(post("/products/" + id + "/photos/" + imageId + "/delete").principal(principal)).andExpect(redirectedUrl("/products/" + id + "/edit"));
        verify(products).removePhoto(id, imageId, me);
        mvc.perform(post("/products/" + id + "/photos/" + imageId + "/cover").principal(principal)).andExpect(redirectedUrl("/products/" + id + "/edit"));
        verify(products).setCover(id, imageId, me);
        UUID other = randomUUID();
        when(products.removePhoto(id, other, me)).thenThrow(new ForbiddenException("Only the seller or an admin can remove photos from this product."));
        mvc.perform(post("/products/" + id + "/photos/" + other + "/delete").principal(principal)).andExpect(status().isForbidden());
    }

    @Test void theSellFormTakesImageLinksOnePerLine() throws Exception {
        signIn(me);
        when(products.publish(any(ProductDraft.class))).thenReturn(Product.builder().id(randomUUID()).ownerId(me.id()).slug("zine").build());
        when(users.findById(me.id())).thenReturn(Optional.of(me));
        mvc.perform(multipart("/products").file(new MockMultipartFile("file", "z.zip", "application/zip", new byte[]{1}))
                .param("name", "Zine").param("category", "Print").param("price", "500").param("color", "#89b2c4").param("photoLinks", " https://x.example/a.jpg \n").principal(principal));
        ArgumentCaptor<ProductDraft> draft = ArgumentCaptor.forClass(ProductDraft.class);
        verify(products).publish(draft.capture());
        assertEquals(List.of("https://x.example/a.jpg"), draft.getValue().photoLinks());
    }

    @Test void theSellerSetsOrRemovesTheVideoFromTheEditor() throws Exception {
        signIn(me);
        UUID id = randomUUID();
        mvc.perform(multipart("/products/" + id + "/video").file(new MockMultipartFile("video", "v.mp4", "video/mp4", new byte[]{1})).principal(principal))
                .andExpect(redirectedUrl("/products/" + id + "/edit"));
        verify(products).setVideoUpload(eq(id), any(com.mafoaka.store.model.product.Upload.class), eq(me));
        mvc.perform(multipart("/products/" + id + "/video").param("videoLink", " https://youtu.be/dQw4w9WgXcQ ").principal(principal)).andExpect(redirectedUrl("/products/" + id + "/edit"));
        verify(products).setVideoLink(id, "https://youtu.be/dQw4w9WgXcQ", me);
        mvc.perform(post("/products/" + id + "/video/delete").principal(principal)).andExpect(redirectedUrl("/products/" + id + "/edit"));
        verify(products).removeVideo(id, me);
    }

    @Test void anInvalidVideoRendersTheEditorAgainWithTheError() throws Exception {
        signIn(me);
        UUID id = randomUUID();
        Product product = Product.builder().id(id).ownerId(me.id()).name("Chair").category("Home").price(new BigDecimal("45000")).color("#89b2c4").build();
        when(products.getForChange(id, me)).thenReturn(product);
        mvc.perform(multipart("/products/" + id + "/video").principal(principal)).andExpect(status().isBadRequest())
                .andExpect(content().string("view:product-edit")).andExpect(model().attribute("error", "Choose a video file or give a video link.")).andExpect(model().attribute("name", "Chair"));
        mvc.perform(multipart("/products/" + id + "/video").param("videoLink", "https://vimeo.com/1").principal(principal)).andExpect(status().isBadRequest())
                .andExpect(model().attribute("error", "A video link must be a YouTube address or an https link to an MP4 or WebM file."));
        mvc.perform(multipart("/products/" + id + "/video").file(new MockMultipartFile("video", "v.mp4", "video/mp4", new byte[]{1})).param("videoLink", "https://youtu.be/dQw4w9WgXcQ").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(model().attribute("error", "A product has one video: a file or a link."));
        verify(products, never()).setVideoLink(any(), any(), any());
        verify(products, never()).setVideoUpload(any(), any(), any());
    }

    @Test void thePublishFormKeepsTheVideoLinkWhenItComesBack() throws Exception {
        signIn(me);
        mvc.perform(multipart("/products").param("name", "Chair").param("category", "Home").param("price", "45000").param("color", "#89b2c4").param("videoLink", "https://vimeo.com/1").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(model().attribute("videoLink", "https://vimeo.com/1"));
    }

    private UUID editableProduct() {
        UUID id = randomUUID();
        when(products.getForChange(id, me)).thenReturn(Product.builder().id(id).ownerId(me.id()).build());
        when(products.update(eq(id), any(com.mafoaka.store.model.product.ProductChange.class), eq(me))).thenReturn(Product.builder().id(id).ownerId(me.id()).slug("stool").build());
        when(users.findById(me.id())).thenReturn(Optional.of(me));
        return id;
    }

    private org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder edit(UUID id) {
        return multipart("/products/" + id + "/edit").param("name", "Stool").param("category", "Home").param("price", "2500").param("color", "#284c60");
    }

    @Test void savingTheEditorRemovesTheMarkedPhotosAndTheVideoAndMakesTheCover() throws Exception {
        signIn(me);
        UUID id = editableProduct(), gone = randomUUID(), cover = randomUUID();
        mvc.perform(edit(id).param("removeImage", gone.toString()).param("coverImage", cover.toString()).param("removeVideo", "true").principal(principal)).andExpect(redirectedUrl("/u/me/stool"));
        verify(products).removePhoto(id, gone, me);
        verify(products).setCover(id, cover, me);
        verify(products).removeVideo(id, me);
    }

    @Test void aCoverRemovedInTheSameSaveIsNotSet() throws Exception {
        signIn(me);
        UUID id = editableProduct(), photo = randomUUID();
        mvc.perform(edit(id).param("removeImage", photo.toString()).param("coverImage", photo.toString()).principal(principal)).andExpect(redirectedUrl("/u/me/stool"));
        verify(products).removePhoto(id, photo, me);
        verify(products, never()).setCover(any(), any(), any());
        verify(products, never()).removeVideo(any(), any());
    }

    @Test void savingTheEditorSetsANewVideoFromAFileOrALink() throws Exception {
        signIn(me);
        UUID id = editableProduct();
        mvc.perform(edit(id).file(new MockMultipartFile("video", "v.mp4", "video/mp4", new byte[]{1})).principal(principal)).andExpect(redirectedUrl("/u/me/stool"));
        verify(products).setVideoUpload(eq(id), any(com.mafoaka.store.model.product.Upload.class), eq(me));
        mvc.perform(edit(id).param("videoLink", " https://youtu.be/dQw4w9WgXcQ ").param("removeVideo", "true").principal(principal)).andExpect(redirectedUrl("/u/me/stool"));
        verify(products).setVideoLink(id, "https://youtu.be/dQw4w9WgXcQ", me);
        verify(products, never()).removeVideo(any(), any());
    }

    @Test void anInvalidVideoInTheEditorChangesNothingAndKeepsTheLink() throws Exception {
        signIn(me);
        UUID id = editableProduct();
        mvc.perform(edit(id).param("videoLink", "https://vimeo.com/1").principal(principal)).andExpect(status().isBadRequest())
                .andExpect(model().attribute("error", "A video link must be a YouTube address or an https link to an MP4 or WebM file.")).andExpect(model().attribute("videoLink", "https://vimeo.com/1"));
        verify(products, never()).update(any(), any(), any());
    }
}

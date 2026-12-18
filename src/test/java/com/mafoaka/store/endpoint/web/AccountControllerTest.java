package com.mafoaka.store.endpoint.web;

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
    private final MockMvc mvc = mvc(new AccountController(products, users, favorites, currentUser, new CreateProductValidator(), new ProductMapper(), new ProductActionsValidator(), new ProductActionMapper(), layout));
    private final AppUser me = AppUser.builder().id(randomUUID()).email("me@x.io").build();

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
        when(users.findById(ownerId)).thenReturn(Optional.of(AppUser.builder().id(ownerId).build()));
        mvc.perform(get("/users/" + ownerId)).andExpect(model().attribute("mine", false)).andExpect(model().attribute("favorites", List.of()))
                .andExpect(model().attribute("favIds", Set.of()));
        UUID missing = randomUUID();
        when(users.findById(missing)).thenReturn(Optional.empty());
        mvc.perform(get("/users/" + missing)).andExpect(status().isNotFound());
    }

    @Test void searchingFiltersTheOwnersProductsAndKeepsTheQuery() throws Exception {
        UUID ownerId = randomUUID();
        List<Product> found = List.of(Product.builder().build());
        when(users.findById(ownerId)).thenReturn(Optional.of(AppUser.builder().id(ownerId).build()));
        when(products.findByOwnerId(ownerId, "zine", null)).thenReturn(found);
        when(products.archiveDays()).thenReturn(30);
        mvc.perform(get("/users/" + ownerId).param("q", " zine ")).andExpect(content().string("view:profile"))
                .andExpect(model().attribute("items", found)).andExpect(model().attribute("q", "zine")).andExpect(model().attribute("userPath", "/users/" + ownerId))
                .andExpect(model().attribute("tab", "products")).andExpect(model().attribute("noun", "product")).andExpect(model().attribute("archiveDays", 30));
    }

    @Test void theHtmxSearchReturnsOnlyTheGridFragment() throws Exception {
        UUID ownerId = randomUUID();
        when(users.findById(ownerId)).thenReturn(Optional.of(AppUser.builder().id(ownerId).build()));
        mvc.perform(get("/users/" + ownerId).header("HX-Request", "true").param("q", "zine"))
                .andExpect(content().string("view:fragments :: userGrid(items=${items},oob=true)")).andExpect(model().attribute("mine", false));
        mvc.perform(get("/users/" + ownerId).header("HX-Request", "true").header("HX-History-Restore-Request", "true")).andExpect(content().string("view:profile"));
        signIn(me);
        when(products.findByOwnerId(me.id(), "", me)).thenReturn(List.of());
        mvc.perform(get("/profile").header("HX-Request", "true").principal(principal))
                .andExpect(content().string("view:fragments :: userGrid(items=${items},oob=true)")).andExpect(model().attribute("mine", true))
                .andExpect(model().attribute("userPath", "/profile"));
    }

    @Test void aTabSwitchReturnsThePanelFragmentWithAnHtmxRequestAndTheFullPageWithout() throws Exception {
        UUID ownerId = randomUUID();
        when(users.findById(ownerId)).thenReturn(Optional.of(AppUser.builder().id(ownerId).build()));
        mvc.perform(get("/users/" + ownerId).header("HX-Request", "true").header("HX-Target", "panel"))
                .andExpect(content().string("view:fragments :: userPanelSwap")).andExpect(model().attribute("tab", "products")).andExpect(model().attribute("favorites", List.of()));
        mvc.perform(get("/users/" + ownerId)).andExpect(content().string("view:profile"));
        mvc.perform(get("/users/" + ownerId).header("HX-Request", "true").header("HX-Target", "panel").header("HX-History-Restore-Request", "true"))
                .andExpect(content().string("view:profile"));
        mvc.perform(get("/users/" + ownerId).header("HX-Request", "true").header("HX-Target", "grid"))
                .andExpect(content().string("view:fragments :: userGrid(items=${items},oob=true)"));
        signIn(me);
        when(favorites.productIds(me.id())).thenReturn(Set.of());
        mvc.perform(get("/profile").header("HX-Request", "true").header("HX-Target", "panel").principal(principal))
                .andExpect(content().string("view:fragments :: userPanelSwap")).andExpect(model().attribute("mine", true));
    }

    @Test void aSellerOrAnAdminManagesTheProductsOfTheListButNobodyElse() throws Exception {
        UUID ownerId = randomUUID();
        when(users.findById(ownerId)).thenReturn(Optional.of(AppUser.builder().id(ownerId).build()));
        mvc.perform(get("/users/" + ownerId)).andExpect(model().attribute("manage", false));
        signIn(me);
        mvc.perform(get("/users/" + ownerId).principal(principal)).andExpect(model().attribute("manage", false));
        AppUser admin = AppUser.builder().id(randomUUID()).email("me@x.io").role(com.mafoaka.store.model.user.Role.ADMIN).build();
        signIn(admin);
        mvc.perform(get("/users/" + ownerId).principal(principal)).andExpect(model().attribute("manage", true));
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
        mvc.perform(post("/products/actions").param("action", "relist").param("ids", id.toString()).param("ownerId", me.id().toString()).param("q", "a b").principal(principal))
                .andExpect(redirectedUrl("/profile?q=a%20b"));
        mvc.perform(post("/products/actions").param("action", "relist").param("ids", id.toString()).param("ownerId", ownerId.toString()).principal(principal))
                .andExpect(redirectedUrl("/users/" + ownerId));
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
        when(products.publish(any(ProductDraft.class))).thenReturn(Product.builder().id(id).build());
        mvc.perform(multipart("/products").file(new MockMultipartFile("file", "z.zip", "application/zip", new byte[]{1}))
                .param("name", "Zine").param("category", "Print").param("price", "500").param("color", "#89b2c4").principal(principal))
                .andExpect(redirectedUrl("/products/" + id));
    }

    @Test void theSellFormSendsTheSourceAndKeepsItWhenTheFormComesBack() throws Exception {
        signIn(me);
        String source = "https://www.facebook.com/ateliervola/posts/1001";
        when(products.publish(any(ProductDraft.class))).thenReturn(Product.builder().id(randomUUID()).build());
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
}

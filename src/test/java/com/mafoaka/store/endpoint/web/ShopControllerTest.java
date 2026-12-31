package com.mafoaka.store.endpoint.web;

import com.mafoaka.store.service.video.VideoResolver;
import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.validator.product.CriteriaValidator;
import com.mafoaka.store.endpoint.rest.mapper.CriterionMapper;
import com.mafoaka.store.model.product.ProductAttribute;
import com.mafoaka.store.model.product.Criterion;
import com.mafoaka.store.endpoint.SessionCart;
import com.mafoaka.store.endpoint.rest.validator.order.CreateOrderValidator;
import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.cart.Cart;
import com.mafoaka.store.model.cart.CartLine;
import com.mafoaka.store.model.order.OrderRecord;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.site.SiteSettings;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.FavoriteService;
import com.mafoaka.store.service.order.OrderService;
import com.mafoaka.store.service.product.ProductService;
import com.mafoaka.store.service.user.UserService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;

class ShopControllerTest extends WebTestSupport {
    private final ProductService products = mock(ProductService.class);
    private final OrderService orders = mock(OrderService.class);
    private final FavoriteService favorites = mock(FavoriteService.class);
    private final UserService users = mock(UserService.class);
    private final MockMvc mvc = mvc(new ShopController(products, cart, orders, favorites, users, currentUser, new SessionCart(), new CreateOrderValidator(), layout, new Paths(users, "https://store.test"),
            new CriteriaValidator(), new CriterionMapper(), new VideoResolver()));
    private final AppUser me = AppUser.builder().id(randomUUID()).email("me@x.io").build();

    private Product product(UUID id) { return Product.builder().id(id).name("Zine").price(new BigDecimal("1000")).build(); }

    @Test void homeListsTheProductsOfACategoryAndTheHeroProduct() throws Exception {
        UUID heroId = randomUUID();
        signIn(me);
        when(site.get()).thenReturn(SiteSettings.builder().heroProduct(true).heroProductId(heroId).build());
        when(products.findById(heroId)).thenReturn(Optional.of(product(heroId)));
        List<Product> found = List.of(product(randomUUID()));
        when(products.list(List.of(new Criterion(ProductAttribute.CATEGORY, "Home", false)), null, me, 1, 500)).thenReturn(found);
        when(favorites.productIds(me.id())).thenReturn(Set.of());
        mvc.perform(get("/").param("category", "Home").principal(principal)).andExpect(status().isOk()).andExpect(content().string("view:index"))
                .andExpect(model().attributeExists("heroProduct", "favIds", "site")).andExpect(model().attribute("products", found))
                .andExpect(model().attribute("currentCategory", "Home"))
                .andExpect(model().attribute("chips", List.of(new FilterChip("category: Home", false, "", "f=-category:Home"))));
    }

    @Test void homeForAGuestHasNoFavoritesAndNoHeroProductWhenTheHeroIsText() throws Exception {
        mvc.perform(get("/")).andExpect(model().attributeDoesNotExist("heroProduct")).andExpect(model().attribute("favIds", Set.of()));
    }

    @Test void detailShowsTheProductAtItsReadableUrlWithItsSellerAndSimilarProducts() throws Exception {
        UUID id = randomUUID(), ownerId = randomUUID();
        Product product = product(id).toBuilder().ownerId(ownerId).slug("zine").build();
        AppUser seller = AppUser.builder().id(ownerId).email("me@x.io").displayName("Seller").handle("seller").build();
        when(users.findByHandle("seller")).thenReturn(Optional.of(seller));
        when(users.findById(ownerId)).thenReturn(Optional.of(seller));
        when(products.getBySlug(ownerId, "zine", null)).thenReturn(product);
        mvc.perform(get("/u/seller/zine")).andExpect(content().string("view:product")).andExpect(model().attribute("seller", seller))
                .andExpect(model().attributeExists("images", "similar")).andExpect(model().attribute("canEdit", false))
                .andExpect(model().attribute("canonical", "https://store.test/u/seller/zine")).andExpect(model().attribute("video", (Object) null));
        when(currentUser.find(principal)).thenReturn(Optional.of(seller));
        when(products.getBySlug(ownerId, "zine", seller)).thenReturn(product);
        mvc.perform(get("/u/seller/zine").principal(principal)).andExpect(model().attribute("canEdit", true));
    }

    @Test void theOldProductUrlMovesPermanentlyToTheReadableOne() throws Exception {
        UUID id = randomUUID(), ownerId = randomUUID(), missing = randomUUID();
        when(products.get(id)).thenReturn(product(id).toBuilder().ownerId(ownerId).slug("zine").build());
        when(users.findById(ownerId)).thenReturn(Optional.of(AppUser.builder().id(ownerId).handle("seller").build()));
        mvc.perform(get("/products/" + id)).andExpect(status().isMovedPermanently()).andExpect(header().string("Location", "/u/seller/zine"));
        when(products.get(missing)).thenThrow(new NotFoundException("none"));
        mvc.perform(get("/products/" + missing)).andExpect(status().isNotFound());
    }

    @Test void anUnknownSellerOrProductIsNotFound() throws Exception {
        UUID ownerId = randomUUID();
        when(users.findByHandle("nobody")).thenReturn(Optional.empty());
        mvc.perform(get("/u/nobody/zine")).andExpect(status().isNotFound());
        when(users.findByHandle("seller")).thenReturn(Optional.of(AppUser.builder().id(ownerId).handle("seller").build()));
        when(products.getBySlug(ownerId, "gone", null)).thenThrow(new NotFoundException("Product gone does not exist."));
        mvc.perform(get("/u/seller/gone")).andExpect(status().isNotFound());
    }

    @Test void theHtmxGridAddsTheFilterOfTheFormAndPushesTheShareableHomeUrl() throws Exception {
        signIn(me);
        List<Criterion> criteria = List.of(new Criterion(ProductAttribute.CATEGORY, "Toys", false), new Criterion(ProductAttribute.SELLER, "zed", true));
        mvc.perform(get("/products").header("HX-Request", "true").param("f", "category:Toys").param("fa", "seller").param("fv", " zed ").param("fx", "true").principal(principal))
                .andExpect(content().string("view:fragments :: homeResults")).andExpect(header().string("HX-Push-Url", "/?f=category:Toys&f=-seller:zed"))
                .andExpect(model().attribute("chips", List.of(
                        new FilterChip("category: Toys", false, "f=-seller:zed", "f=-category:Toys&f=-seller:zed"),
                        new FilterChip("not seller: zed", true, "f=category:Toys", "f=category:Toys&f=seller:zed"))))
                .andExpect(model().attributeDoesNotExist("currentCategory"));
        verify(products).list(criteria, null, me, 1, 500);
        mvc.perform(get("/products").header("HX-Request", "true")).andExpect(header().string("HX-Push-Url", "/"));
    }

    @Test void anUnknownFilterIsABadRequestAndAReloadOfAPushedUrlLandsOnTheHomePage() throws Exception {
        mvc.perform(get("/").param("f", "price:3")).andExpect(status().isBadRequest());
        mvc.perform(get("/products?f=category:Toys")).andExpect(redirectedUrl("/?f=category:Toys"));
        mvc.perform(get("/products")).andExpect(redirectedUrl("/"));
    }

    @Test void addPutsOneUnitInTheCartAndIgnoresADeletedProduct() throws Exception {
        UUID id = randomUUID(), gone = randomUUID();
        when(cart.lines(any(Cart.class), any())).thenReturn(List.of(new CartLine(product(id), 2)));
        mvc.perform(post("/cart/add/" + id)).andExpect(content().string("view:fragments :: cart")).andExpect(model().attribute("cartCount", 2))
                .andExpect(model().attribute("total", new BigDecimal("2000")));
        verify(cart).add(any(Cart.class), isNull(), eq(id));
        when(cart.add(any(Cart.class), any(), eq(gone))).thenThrow(new NotFoundException("gone"));
        mvc.perform(post("/cart/add/" + gone)).andExpect(status().isOk());
    }

    @Test void removeAndShowTheCartForASignedInUser() throws Exception {
        UUID id = randomUUID();
        signIn(me);
        mvc.perform(post("/cart/remove/" + id).principal(principal)).andExpect(content().string("view:fragments :: cart"));
        verify(cart).remove(any(Cart.class), eq(me.id()), eq(id));
        mvc.perform(get("/cart").principal(principal)).andExpect(model().attribute("me", me));
    }

    @Test void checkoutRedirectsHtmxToThePaymentPage() throws Exception {
        signIn(me);
        when(orders.checkout(any(Cart.class), eq(me.id()), eq("Hery"), eq("h@x.io"))).thenReturn(OrderRecord.builder().payUrl("https://pay/x").build());
        mvc.perform(post("/checkout").param("name", "Hery").param("email", "h@x.io").principal(principal)).andExpect(header().string("HX-Redirect", "https://pay/x"));
    }

    @Test void checkoutShowsTheErrorOfAnInvalidFormOrAFailedPayment() throws Exception {
        mvc.perform(post("/checkout").param("name", " ").param("email", "h@x.io")).andExpect(model().attribute("error", "Add items and enter a valid name and email."))
                .andExpect(header().doesNotExist("HX-Redirect"));
        when(orders.checkout(any(Cart.class), isNull(), eq("Hery"), eq("h@x.io"))).thenThrow(new BadGatewayException("Payments are not configured."));
        mvc.perform(post("/checkout").param("name", "Hery").param("email", "h@x.io")).andExpect(model().attribute("error", "Payments are not configured."));
        when(orders.checkout(any(Cart.class), isNull(), eq("Hery"), eq("h@x.io"))).thenThrow(new BadRequestException("Minimum order is 300 Ar."));
        mvc.perform(post("/checkout").param("name", "Hery").param("email", "h@x.io")).andExpect(model().attribute("error", "Minimum order is 300 Ar."));
    }

    @Test void detailCarriesTheVideoOfTheProduct() throws Exception {
        UUID id = randomUUID(), ownerId = randomUUID();
        Product product = product(id).toBuilder().ownerId(ownerId).slug("zine").videoKey("vk").build();
        AppUser seller = AppUser.builder().id(ownerId).handle("seller").build();
        when(users.findByHandle("seller")).thenReturn(Optional.of(seller));
        when(users.findById(ownerId)).thenReturn(Optional.of(seller));
        when(products.getBySlug(ownerId, "zine", null)).thenReturn(product);
        mvc.perform(get("/u/seller/zine")).andExpect(model().attribute("video", new com.mafoaka.store.model.video.Video(com.mafoaka.store.model.video.VideoKind.UPLOAD, "/v1/videos/vk")));
    }
}

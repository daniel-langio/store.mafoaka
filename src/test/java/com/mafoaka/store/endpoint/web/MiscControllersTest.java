package com.mafoaka.store.endpoint.web;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.mapper.DownloadResponseMapper;
import com.mafoaka.store.endpoint.rest.mapper.SiteSettingsMapper;
import com.mafoaka.store.endpoint.rest.validator.order.PapiSignatureValidator;
import com.mafoaka.store.endpoint.rest.validator.site.SiteSettingsValidator;
import com.mafoaka.store.endpoint.rest.validator.user.CreateUserValidator;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.ConflictException;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.exception.GoneException;
import com.mafoaka.store.exception.InternalServerException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.order.DownloadContent;
import com.mafoaka.store.model.order.OrderRecord;
import com.mafoaka.store.model.order.PaymentStatus;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.model.user.Role;
import com.mafoaka.store.service.SiteSettingsService;
import com.mafoaka.store.service.order.DownloadService;
import com.mafoaka.store.service.order.OrderService;
import com.mafoaka.store.service.order.Papi;
import com.mafoaka.store.service.product.ImageStore;
import com.mafoaka.store.service.product.ProductService;
import com.mafoaka.store.service.user.UserService;
import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;

class MiscControllersTest extends WebTestSupport {
    private final UserService users = mock(UserService.class);
    private final MockMvc auth = mvc(new AuthController(users, new CreateUserValidator(), layout));

    @Test void showsTheLoginAndRegisterForms() throws Exception {
        auth.perform(get("/login")).andExpect(content().string("view:login"));
        auth.perform(get("/register")).andExpect(content().string("view:register"));
    }

    @Test void registersAUserAndRedirectsToTheLogin() throws Exception {
        auth.perform(post("/register").param("email", "h@x.io").param("name", "Hery").param("password", "secret123")).andExpect(redirectedUrl("/login?registered"));
        verify(users).register("h@x.io", "Hery", "secret123", Role.USER);
    }

    @Test void registeringKeepsTheNextPageOfTheLogin() throws Exception {
        auth.perform(post("/register").param("email", "h@x.io").param("name", "Hery").param("password", "secret123").param("next", "/articles/new?a=1"))
                .andExpect(redirectedUrl("/login?registered&next=%2Farticles%2Fnew%3Fa%3D1"));
        auth.perform(get("/register").param("next", "/articles/new")).andExpect(model().attribute("next", "/articles/new"));
    }

    @Test void registerRendersTheFormAgainOnAnInvalidOrDuplicateUser() throws Exception {
        auth.perform(post("/register").param("email", "nope").param("name", "Hery").param("password", "secret123"))
                .andExpect(status().isBadRequest()).andExpect(content().string("view:register")).andExpect(model().attribute("error", "Enter a valid email.")).andExpect(model().attribute("name", "Hery"));
        when(users.register("h@x.io", "Hery", "secret123", Role.USER)).thenThrow(new ConflictException("That email is already registered."));
        auth.perform(post("/register").param("email", "h@x.io").param("name", "Hery").param("password", "secret123"))
                .andExpect(status().isConflict()).andExpect(model().attribute("error", "That email is already registered."));
    }

    private final SiteSettingsService siteService = mock(SiteSettingsService.class);
    private final ProductService products = mock(ProductService.class);
    private final MockMvc admin = mvc(new AdminController(siteService, products, new SiteSettingsValidator(), new SiteSettingsMapper(), currentUser, layout));

    @Test void adminSeesTheEditorWithTheChosenHeroProductOnly() throws Exception {
        admin.perform(get("/admin/site")).andExpect(content().string("view:admin")).andExpect(model().attributeDoesNotExist("heroProduct", "products"));
        UUID heroId = randomUUID();
        com.mafoaka.store.model.product.Product hero = com.mafoaka.store.model.product.Product.builder().id(heroId).name("Zine").build();
        when(site.get()).thenReturn(com.mafoaka.store.model.site.SiteSettings.builder().heroProductId(heroId).build());
        when(products.findById(heroId)).thenReturn(Optional.of(hero));
        admin.perform(get("/admin/site")).andExpect(model().attribute("heroProduct", hero));
    }

    @Test void theProductPickerAnswersTheFirstListedProductsMatchingTheSearch() throws Exception {
        List<com.mafoaka.store.model.product.Product> found = List.of(com.mafoaka.store.model.product.Product.builder().id(randomUUID()).name("Zine").build());
        when(products.list(List.of(), "zin", null, 1, 20)).thenReturn(found);
        admin.perform(get("/admin/products").header("HX-Request", "true").param("q", "zin"))
                .andExpect(content().string("view:fragments :: productPicks")).andExpect(model().attribute("items", found)).andExpect(model().attribute("pickSize", 20));
    }

    @Test void adminSavesTheSettings() throws Exception {
        signIn(AppUser.builder().id(randomUUID()).role(Role.ADMIN).build());
        admin.perform(post("/admin/site").param("barText", "bar").param("barEnabled", "true").param("heroMode", "text").param("heroTitle", "Title").param("heroSubtitle", "sub").principal(principal))
                .andExpect(redirectedUrl("/admin/site?saved"));
        verify(siteService).update(any(AppUser.class), any(com.mafoaka.store.model.site.SiteSettings.class));
    }

    @Test void adminSeesTheErrorOfInvalidSettings() throws Exception {
        admin.perform(post("/admin/site").param("barText", "bar").param("heroMode", "text").param("heroTitle", " ").param("heroSubtitle", "sub"))
                .andExpect(status().isBadRequest()).andExpect(content().string("view:admin")).andExpect(model().attribute("error", "Hero title is required (max 80); subtitle max 80."));
    }

    @Test void aNonAdminSaveIsForbidden() throws Exception {
        signIn(AppUser.builder().id(randomUUID()).build());
        when(siteService.update(any(AppUser.class), any(com.mafoaka.store.model.site.SiteSettings.class))).thenThrow(new ForbiddenException("no"));
        admin.perform(post("/admin/site").param("barText", "bar").param("heroMode", "text").param("heroTitle", "T").param("heroSubtitle", "").principal(principal))
                .andExpect(status().isForbidden());
    }

    private final ImageStore images = mock(ImageStore.class);
    private final MockMvc image = mvc(new ImageController(images, new com.mafoaka.store.endpoint.rest.mapper.ImageResponseMapper()));

    @Test void servesAPhotoCachedForAYear() throws Exception {
        String key = randomUUID().toString();
        when(images.read(key, "thumb")).thenReturn(new byte[]{1});
        image.perform(get("/img/" + key + "/thumb")).andExpect(status().isOk()).andExpect(content().contentType("image/jpeg"))
                .andExpect(header().string("Cache-Control", "max-age=31536000, public, immutable"));
    }

    @Test void aMissingPhotoIsNotFound() throws Exception {
        when(images.read("k", "full")).thenThrow(new NotFoundException("none"));
        image.perform(get("/img/k/full")).andExpect(status().isNotFound());
    }

    private final DownloadService downloads = mock(DownloadService.class);
    private final MockMvc download = mvc(new DownloadController(downloads, new DownloadResponseMapper(downloads)));

    @Test void streamsAPurchasedFile() throws Exception {
        when(downloads.open("t")).thenReturn(new DownloadContent("a.pdf", new ByteArrayInputStream(new byte[0]), "r"));
        download.perform(get("/download/t")).andExpect(request().asyncStarted()).andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("a.pdf")));
    }

    @Test void downloadErrorsKeepTheirStatusAndText() throws Exception {
        when(downloads.open("none")).thenThrow(new NotFoundException("none"));
        when(downloads.open("used")).thenThrow(new GoneException("This download link has expired or was already used."));
        when(downloads.open("broken")).thenThrow(new InternalServerException("File unavailable, contact the store."));
        download.perform(get("/download/none")).andExpect(status().isNotFound());
        var used = download.perform(get("/download/used")).andExpect(request().asyncStarted()).andReturn();
        download.perform(asyncDispatch(used)).andExpect(status().isGone()).andExpect(content().string("This download link has expired or was already used."));
        var broken = download.perform(get("/download/broken")).andExpect(request().asyncStarted()).andReturn();
        download.perform(asyncDispatch(broken)).andExpect(status().isInternalServerError()).andExpect(content().string("File unavailable, contact the store."));
    }

    private final OrderService orders = mock(OrderService.class);
    private final Papi papi = mock(Papi.class);
    private final MockMvc payment = mvc(new PaymentController(orders, new PapiSignatureValidator(papi), layout));

    private String notification(UUID reference, String status) {
        return "{\"merchantPaymentReference\":\"" + reference + "\",\"notificationToken\":\"tok\",\"paymentStatus\":\"" + status + "\"}";
    }

    @Test void theWebhookAppliesAVerifiedNotification() throws Exception {
        UUID orderId = randomUUID();
        when(papi.verify(any(byte[].class), eq("sig"))).thenReturn(true);
        payment.perform(post("/papi/notify").header("X-Papi-Signature", "sig").content(notification(orderId, "SUCCESS"))).andExpect(status().isOk());
        verify(orders).applyNotification(orderId, "tok", PaymentStatus.SUCCESS);
    }

    @Test void theWebhookRefusesABadSignature() throws Exception {
        payment.perform(post("/papi/notify").content(notification(randomUUID(), "SUCCESS"))).andExpect(status().isUnauthorized());
        verifyNoInteractions(orders);
    }

    @Test void theWebhookIgnoresForeignReferencesUnknownOrdersAndUnknownStatuses() throws Exception {
        UUID orderId = randomUUID();
        when(papi.verify(any(byte[].class), eq("sig"))).thenReturn(true);
        payment.perform(post("/papi/notify").header("X-Papi-Signature", "sig").content(notification(orderId, "WEIRD"))).andExpect(status().isOk());
        verify(orders).applyNotification(orderId, "tok", PaymentStatus.PENDING);
        when(orders.applyNotification(orderId, "tok", PaymentStatus.SUCCESS)).thenThrow(new NotFoundException("none"));
        payment.perform(post("/papi/notify").header("X-Papi-Signature", "sig").content(notification(orderId, "SUCCESS"))).andExpect(status().isOk());
        payment.perform(post("/papi/notify").header("X-Papi-Signature", "sig").content("{\"merchantPaymentReference\":\"PAPI-1\"}")).andExpect(status().isOk());
    }

    @Test void theOrderPageShowsTheStatusAndTheDownloads() throws Exception {
        UUID orderId = randomUUID();
        OrderRecord order = OrderRecord.builder().id(orderId).build();
        when(orders.refresh(orderId)).thenReturn(order);
        when(orders.downloads(order)).thenReturn(List.of());
        payment.perform(get("/orders/" + orderId)).andExpect(content().string("view:order")).andExpect(model().attribute("order", order));
        UUID missing = randomUUID();
        when(orders.refresh(missing)).thenThrow(new NotFoundException("none"));
        payment.perform(get("/orders/" + missing)).andExpect(status().isNotFound());
    }

    @Test void anOversizedUploadRedirectsToTheSellForm() {
        assertEquals("redirect:/products/new?toolarge", new UploadAdvice().tooBig());
    }
}

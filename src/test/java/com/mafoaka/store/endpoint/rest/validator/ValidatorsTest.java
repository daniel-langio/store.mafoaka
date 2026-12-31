package com.mafoaka.store.endpoint.rest.validator;

import com.mafoaka.store.service.video.VideoResolver;
import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.mafoaka.store.endpoint.rest.model.order.CreateOrder;
import com.mafoaka.store.endpoint.rest.model.product.CreateProduct;
import com.mafoaka.store.endpoint.rest.model.site.SiteSettings;
import com.mafoaka.store.endpoint.rest.model.user.CreateUser;
import com.mafoaka.store.endpoint.rest.validator.order.CreateOrderValidator;
import com.mafoaka.store.endpoint.rest.validator.order.PapiSignatureValidator;
import com.mafoaka.store.endpoint.rest.validator.product.CreateProductValidator;
import com.mafoaka.store.endpoint.rest.validator.site.SiteSettingsValidator;
import com.mafoaka.store.endpoint.rest.validator.user.CreateUserValidator;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.UnauthorizedException;
import com.mafoaka.store.service.order.Papi;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.multipart.MultipartFile;

class ValidatorsTest {
    private final CreateProductValidator product = new CreateProductValidator(new VideoResolver());

    private CreateProduct validProduct() {
        return new CreateProduct("Zine", "Print", new BigDecimal("300"), "#89b2c4", "d", "m", null, null, null, null, null, null, null);
    }

    @Test void asksTheFileOfADigitalProductAndNoFileOfAPhysicalOne() {
        MultipartFile file = mock(MultipartFile.class);
        when(file.isEmpty()).thenReturn(false);
        MultipartFile empty = mock(MultipartFile.class);
        when(empty.isEmpty()).thenReturn(true);
        CreateProduct valid = validProduct();
        assertEquals("A digital product needs its file.", message(() -> product.validate(withDigital(valid, true, null))));
        assertEquals("A digital product needs its file.", message(() -> product.validate(withDigital(valid, true, empty))));
        assertEquals("A physical product has no file.", message(() -> product.validate(withDigital(valid, false, file))));
        assertDoesNotThrow(() -> product.validate(withDigital(valid, true, file)));
        assertDoesNotThrow(() -> product.validate(withDigital(valid, false, empty)));
        assertDoesNotThrow(() -> product.validate(withDigital(valid, null, file)));
        assertDoesNotThrow(() -> product.validate(withDigital(valid, null, null)));
    }

    private CreateProduct withDigital(CreateProduct base, Boolean digital, MultipartFile file) {
        return new CreateProduct(base.name(), base.category(), base.price(), base.color(), base.description(), base.deliveryText(), file, null, null, null, digital, null, null);
    }

    private String message(Runnable validation) { return assertThrows(BadRequestException.class, validation::run).getMessage(); }

    @Test void acceptsAValidProductAndExposesTheColors() {
        assertDoesNotThrow(() -> product.validate(validProduct()));
        assertEquals(8, product.colors().size());
    }

    @Test void rejectsEachInvalidProductField() {
        var valid = validProduct();
        assertEquals("The product is required.", message(() -> product.validate(null)));
        assertEquals("Name must be 1-120 characters.", message(() -> product.validate(new CreateProduct(" ", "Print", valid.price(), valid.color(), null, null, null, null, null, null, null, null, null))));
        assertEquals("Name must be 1-120 characters.", message(() -> product.validate(new CreateProduct("n".repeat(121), "Print", valid.price(), valid.color(), null, null, null, null, null, null, null, null, null))));
        assertEquals("Category must be 1-40 characters.", message(() -> product.validate(new CreateProduct("Zine", null, valid.price(), valid.color(), null, null, null, null, null, null, null, null, null))));
        assertEquals("Price must be between 300 and 100 000 000 Ar.", message(() -> product.validate(new CreateProduct("Zine", "Print", null, valid.color(), null, null, null, null, null, null, null, null, null))));
        assertEquals("Price must be between 300 and 100 000 000 Ar.", message(() -> product.validate(new CreateProduct("Zine", "Print", new BigDecimal("299"), valid.color(), null, null, null, null, null, null, null, null, null))));
        assertEquals("Price must be between 300 and 100 000 000 Ar.", message(() -> product.validate(new CreateProduct("Zine", "Print", new BigDecimal("100000001"), valid.color(), null, null, null, null, null, null, null, null, null))));
        assertEquals("The message to the buyer is limited to 2000 characters.", message(() -> product.validate(new CreateProduct("Zine", "Print", valid.price(), valid.color(), null, "d".repeat(2001), null, null, null, null, null, null, null))));
        assertEquals("Description is limited to 2000 characters.", message(() -> product.validate(new CreateProduct("Zine", "Print", valid.price(), valid.color(), "d".repeat(2001), null, null, null, null, null, null, null, null))));
        assertEquals("Pick one of the colors.", message(() -> product.validate(new CreateProduct("Zine", "Print", valid.price(), "red", null, null, null, null, null, null, null, null, null))));
    }

    @Test void limitsThePhotosToSixIgnoringEmptyOnes() {
        MultipartFile photo = mock(MultipartFile.class), empty = mock(MultipartFile.class);
        when(empty.isEmpty()).thenReturn(true);
        var valid = validProduct();
        List<MultipartFile> six = Collections.nCopies(6, photo);
        assertDoesNotThrow(() -> product.validate(new CreateProduct("Zine", "Print", valid.price(), valid.color(), null, null, null, java.util.stream.Stream.concat(six.stream(), java.util.stream.Stream.of(empty)).toList(), null, null, null, null, null)));
        assertEquals("You can add up to 6 photos.", message(() -> product.validate(new CreateProduct("Zine", "Print", valid.price(), valid.color(), null, null, null, Collections.nCopies(7, photo), null, null, null, null, null))));
    }

    @Test void validatesSiteSettings() {
        var validator = new SiteSettingsValidator();
        assertDoesNotThrow(() -> validator.validate(new SiteSettings(true, null, "text", "Title", null, null)));
        assertDoesNotThrow(() -> validator.validate(new SiteSettings(true, null, "none", "Title", null, null)));
        assertDoesNotThrow(() -> validator.validate(new SiteSettings(true, "bar", "product", "Title", "sub", randomUUID())));
        assertEquals("The site settings are required.", message(() -> validator.validate(null)));
        assertEquals("Top bar text is limited to 120 characters.", message(() -> validator.validate(new SiteSettings(true, "b".repeat(121), "text", "Title", "", null))));
        assertEquals("Hero title is required (max 80); subtitle max 80.", message(() -> validator.validate(new SiteSettings(true, "", "text", " ", "", null))));
        assertEquals("Hero title is required (max 80); subtitle max 80.", message(() -> validator.validate(new SiteSettings(true, "", "text", "t".repeat(81), "", null))));
        assertEquals("Hero title is required (max 80); subtitle max 80.", message(() -> validator.validate(new SiteSettings(true, "", "text", "t", "s".repeat(81), null))));
        assertEquals("Hero mode must be text, product or none.", message(() -> validator.validate(new SiteSettings(true, "", "other", "t", "", null))));
    }

    @Test void validatesAUser() {
        var validator = new CreateUserValidator();
        assertDoesNotThrow(() -> validator.validate(new CreateUser(" h@x.io ", " Hery ", "secret123")));
        assertEquals("The user is required.", message(() -> validator.validate(null)));
        assertEquals("Enter a valid email.", message(() -> validator.validate(new CreateUser("nope", "Hery", "secret123"))));
        assertEquals("Enter a valid email.", message(() -> validator.validate(new CreateUser(null, "Hery", "secret123"))));
        assertEquals("Enter a valid email.", message(() -> validator.validate(new CreateUser("a".repeat(250) + "@x.io", "Hery", "secret123"))));
        assertEquals("Name must be 1-60 characters.", message(() -> validator.validate(new CreateUser("h@x.io", null, "secret123"))));
        assertEquals("Name must be 1-60 characters.", message(() -> validator.validate(new CreateUser("h@x.io", "n".repeat(61), "secret123"))));
        assertEquals("Password must be 8-72 characters.", message(() -> validator.validate(new CreateUser("h@x.io", "Hery", null))));
        assertEquals("Password must be 8-72 characters.", message(() -> validator.validate(new CreateUser("h@x.io", "Hery", "short"))));
        assertEquals("Password must be 8-72 characters.", message(() -> validator.validate(new CreateUser("h@x.io", "Hery", "p".repeat(73)))));
    }

    @Test void validatesAnOrder() {
        var validator = new CreateOrderValidator();
        assertDoesNotThrow(() -> validator.validate(new CreateOrder("Hery", "h@x.io")));
        assertThrows(BadRequestException.class, () -> validator.validate(null));
        assertThrows(BadRequestException.class, () -> validator.validate(new CreateOrder(null, "h@x.io")));
        assertThrows(BadRequestException.class, () -> validator.validate(new CreateOrder(" ", "h@x.io")));
        assertThrows(BadRequestException.class, () -> validator.validate(new CreateOrder("Hery", null)));
        assertThrows(BadRequestException.class, () -> validator.validate(new CreateOrder("Hery", "nope")));
    }

    @Test void refusesAnInvalidPapiSignature() {
        Papi papi = mock(Papi.class);
        byte[] body = {1};
        when(papi.verify(body, "good")).thenReturn(true);
        var validator = new PapiSignatureValidator(papi);
        assertDoesNotThrow(() -> validator.validate(body, "good"));
        assertThrows(UnauthorizedException.class, () -> validator.validate(body, "bad"));
    }

    @Test void validatesThePageAndItsSize() {
        var validator = new com.mafoaka.store.endpoint.rest.validator.PageValidator();
        assertDoesNotThrow(() -> validator.validate(1, 20));
        assertDoesNotThrow(() -> validator.validate(3, 500));
        assertEquals("page must be at least 1.", message(() -> validator.validate(0, 20)));
        assertEquals("pageSize must be between 1 and 500.", message(() -> validator.validate(1, 0)));
        assertEquals("pageSize must be between 1 and 500.", message(() -> validator.validate(1, 501)));
    }

    @Test void validatesCartAndFavoriteCreation() {
        var cart = new com.mafoaka.store.endpoint.rest.validator.cart.CreateCartItemValidator();
        var favorite = new com.mafoaka.store.endpoint.rest.validator.favorite.CreateFavoriteValidator();
        assertDoesNotThrow(() -> cart.validate(new com.mafoaka.store.endpoint.rest.model.cart.CreateCartItem(randomUUID())));
        assertDoesNotThrow(() -> favorite.validate(new com.mafoaka.store.endpoint.rest.model.favorite.CreateFavorite(randomUUID())));
        assertEquals("productId is required.", message(() -> cart.validate(null)));
        assertEquals("productId is required.", message(() -> cart.validate(new com.mafoaka.store.endpoint.rest.model.cart.CreateCartItem(null))));
        assertEquals("productId is required.", message(() -> favorite.validate(null)));
        assertEquals("productId is required.", message(() -> favorite.validate(new com.mafoaka.store.endpoint.rest.model.favorite.CreateFavorite(null))));
    }

    @Test void validatesAPaymentNotification() {
        var validator = new com.mafoaka.store.endpoint.rest.validator.order.PaymentNotificationValidator();
        var status = com.mafoaka.store.model.order.PaymentStatus.SUCCESS;
        assertDoesNotThrow(() -> validator.validate(new com.mafoaka.store.endpoint.rest.model.order.PaymentNotification(randomUUID(), "tok", status)));
        assertThrows(BadRequestException.class, () -> validator.validate(null));
        assertThrows(BadRequestException.class, () -> validator.validate(new com.mafoaka.store.endpoint.rest.model.order.PaymentNotification(null, "tok", status)));
        assertThrows(BadRequestException.class, () -> validator.validate(new com.mafoaka.store.endpoint.rest.model.order.PaymentNotification(randomUUID(), null, status)));
        assertThrows(BadRequestException.class, () -> validator.validate(new com.mafoaka.store.endpoint.rest.model.order.PaymentNotification(randomUUID(), "tok", null)));
    }

    @Test void aSourceUrlIsOptionalAndMustBeAnAbsoluteWebAddress() {
        for (String url : new String[]{null, "", " ", "https://www.facebook.com/ateliervola/posts/1001", "http://example.com/a?b=c"})
            assertDoesNotThrow(() -> product.validate(new CreateProduct("Zine", "Print", new BigDecimal("300"), "#89b2c4", "d", "m", null, null, url, null, null, null, null)), url);
        String expected = "Source URL must be an absolute http or https URL of at most 2048 characters.";
        for (String url : new String[]{"ftp://example.com/a", "javascript:alert(1)", "/posts/1", "not a url", "http://", "https://example.com/" + "a".repeat(2040), "mailto:a@b.c"})
            assertEquals(expected, message(() -> product.validate(new CreateProduct("Zine", "Print", new BigDecimal("300"), "#89b2c4", "d", "m", null, null, url, null, null, null, null))), url);
    }

    @Test void anUpdateChecksOnlyTheFieldsThatAreSet() {
        var update = new com.mafoaka.store.endpoint.rest.validator.product.UpdateProductValidator(product);
        assertDoesNotThrow(() -> update.validate(new com.mafoaka.store.endpoint.rest.model.product.UpdateProduct(null, null, null, null, null, null)));
        assertDoesNotThrow(() -> update.validate(new com.mafoaka.store.endpoint.rest.model.product.UpdateProduct("Stool", "Home", new BigDecimal("300"), "", "#89b2c4", "")));
        assertEquals("The change is required.", message(() -> update.validate(null)));
        assertEquals("Name must be 1-120 characters.", message(() -> update.validate(new com.mafoaka.store.endpoint.rest.model.product.UpdateProduct(" ", null, null, null, null, null))));
        assertEquals("Category must be 1-40 characters.", message(() -> update.validate(new com.mafoaka.store.endpoint.rest.model.product.UpdateProduct(null, "", null, null, null, null))));
        assertEquals("Description is limited to 2000 characters.", message(() -> update.validate(new com.mafoaka.store.endpoint.rest.model.product.UpdateProduct(null, null, null, "d".repeat(2001), null, null))));
        assertEquals("Pick one of the colors.", message(() -> update.validate(new com.mafoaka.store.endpoint.rest.model.product.UpdateProduct(null, null, null, null, "red", null))));
        assertEquals("Source URL must be an absolute http or https URL of at most 2048 characters.",
                message(() -> update.validate(new com.mafoaka.store.endpoint.rest.model.product.UpdateProduct(null, null, null, null, null, "ftp://x"))));
    }

    @Test void anImageLinkIsAnAbsoluteHttpsUrlOfAtMost2048Characters() {
        assertDoesNotThrow(() -> product.validateImageLink("https://scontent.example.net/v/a.jpg?oe=1"));
        for (String link : new String[]{null, "", "http://x.example/a.jpg", "https://", "/a.jpg", "https://x.example/" + "a".repeat(2040)})
            assertEquals("An image link must be an absolute https URL of at most 2048 characters.", message(() -> product.validateImageLink(link)), link);
    }

    @Test void acceptsOneVideoAFileOrAValidLink() {
        MultipartFile file = mock(MultipartFile.class);
        when(file.isEmpty()).thenReturn(false);
        CreateProduct valid = validProduct();
        assertDoesNotThrow(() -> product.validate(withVideo(valid, file, null)));
        assertDoesNotThrow(() -> product.validate(withVideo(valid, null, "https://youtu.be/dQw4w9WgXcQ")));
        assertDoesNotThrow(() -> product.validate(withVideo(valid, null, " ")));
        assertEquals("A product has one video: a file or a link.", message(() -> product.validate(withVideo(valid, file, "https://youtu.be/dQw4w9WgXcQ"))));
        assertEquals("A video link must be a YouTube address or an https link to an MP4 or WebM file.", message(() -> product.validate(withVideo(valid, null, "https://vimeo.com/1"))));
        assertEquals("A video link must be a YouTube address or an https link to an MP4 or WebM file.", message(() -> product.validateVideoLink(null)));
    }

    private CreateProduct withVideo(CreateProduct base, MultipartFile video, String link) {
        return new CreateProduct(base.name(), base.category(), base.price(), base.color(), base.description(), base.deliveryText(), null, null, null, null, null, video, link);
    }
}

package com.mafoaka.store.endpoint.web;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.site.SiteSettings;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.user.UserService;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

/** Renders the real templates with the Spring dialect, so an expression Thymeleaf refuses (such as a bean reference in a link) fails here and not in production. */
class TemplateRenderTest {
    private final UserService users = mock(UserService.class);
    private final UUID sellerId = randomUUID();
    private final AppUser seller = AppUser.builder().id(sellerId).displayName("MAFOAKA").handle("mafoaka").build();
    private final Product product = Product.builder().id(randomUUID()).ownerId(sellerId).name("Voiture téléguidée").slug("voiture-teleguidee")
            .category("Toys").color("#89b2c4").price(new BigDecimal("120000")).build();

    private String render(String template, Set<String> fragments, Map<String, Object> variables) {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/");
        var exchange = JakartaServletWebApplication.buildApplication(new MockServletContext()).buildExchange(request, new MockHttpServletResponse());
        when(users.findById(sellerId)).thenReturn(Optional.of(seller));
        Map<String, Object> all = new HashMap<>(variables);
        all.put("paths", new Paths(users, "https://store.test"));
        return engine.process(template, fragments, new WebContext(exchange, Locale.ENGLISH, all));
    }

    @Test void aProductCardLinksToTheReadableUrlOfTheProduct() {
        String html = render("fragments", Set.of("grid"), Map.of("items", List.of(product), "favIds", Set.of()));
        assertTrue(html.contains("href=\"/u/mafoaka/voiture-teleguidee\""), html);
        assertTrue(html.contains("120 000 Ar"), html);
    }

    @Test void theProductPageRendersWithItsSellerLink() {
        Map<String, Object> variables = new HashMap<>();
        variables.put("product", product);
        variables.put("seller", seller);
        variables.put("images", List.of());
        variables.put("similar", List.of());
        variables.put("favIds", Set.of());
        variables.put("canEdit", false);
        variables.put("site", SiteSettings.builder().build());
        variables.put("cartCount", 0);
        variables.put("featuredFilters", List.of());
        variables.put("currentPath", "/u/mafoaka/voiture-teleguidee");
        variables.put("canonical", "https://store.test/u/mafoaka/voiture-teleguidee");
        String html = render("product", Set.of(), variables);
        assertTrue(html.contains("href=\"/u/mafoaka\""), html);
        assertTrue(html.contains("<link rel=\"canonical\" href=\"https://store.test/u/mafoaka/voiture-teleguidee\">"), html);
    }

    @Test void theHomeResultsShowTheFiltersAsChipsWithTheirLinksAndTheGrid() {
        Map<String, Object> variables = new HashMap<>();
        variables.put("products", List.of(product));
        variables.put("favIds", Set.of());
        variables.put("criteria", List.of(new com.mafoaka.store.model.product.Criterion(com.mafoaka.store.model.product.ProductAttribute.SELLER, "zed", true)));
        variables.put("chips", List.of(new FilterChip("not seller: zed", true, "", "f=seller:zed")));
        variables.put("attributes", com.mafoaka.store.model.product.ProductAttribute.values());
        String html = render("fragments", Set.of("homeResults"), variables);
        assertTrue(html.contains("hx-get=\"/products?f=seller:zed\""), html);
        assertTrue(html.contains("aria-label=\"Remove the filter not seller: zed\""), html);
        assertTrue(html.contains("<input type=\"hidden\" name=\"f\" value=\"-seller:zed\">"), html);
        assertTrue(html.contains("href=\"/u/mafoaka/voiture-teleguidee\""), html);
    }

    @Test void theProductPicksAreChoiceButtonsAndSayWhenThereAreMore() {
        String html = render("fragments", Set.of("productPicks"), Map.of("items", List.of(product), "pickSize", 1));
        assertTrue(html.contains("data-pick=\"" + product.id() + "\""), html);
        assertTrue(html.contains("data-pick-name=\"Voiture téléguidée\""), html);
        assertTrue(html.contains("Showing the first 1: refine the search to find others."), html);
        assertTrue(render("fragments", Set.of("productPicks"), Map.of("items", List.of(), "pickSize", 20)).contains("No product matches."));
    }

    @Test void theSiteEditorShowsTheChosenProductAndThePickerDialog() {
        Map<String, Object> variables = new HashMap<>();
        variables.put("site", SiteSettings.builder().heroProduct(true).heroProductId(product.id()).build());
        variables.put("heroProduct", product);
        variables.put("cartCount", 0);
        variables.put("featuredFilters", List.of());
        variables.put("currentPath", "/admin/site");
        String html = render("admin", Set.of(), variables);
        assertTrue(html.contains("<input type=\"hidden\" id=\"heroProductId\" name=\"heroProductId\" value=\"" + product.id() + "\">"), html);
        assertTrue(html.contains("<span id=\"heroProduct-name\">Voiture téléguidée</span>"), html);
        assertTrue(html.contains("<dialog class=\"picker\" id=\"heroProduct-pick\""), html);
    }
}

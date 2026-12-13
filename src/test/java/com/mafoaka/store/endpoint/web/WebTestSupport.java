package com.mafoaka.store.endpoint.web;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.SessionCart;
import com.mafoaka.store.model.site.SiteSettings;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.SiteSettingsService;
import com.mafoaka.store.service.cart.CartService;
import java.security.Principal;
import java.util.List;
import java.util.Optional;
import com.mafoaka.store.exception.WebExceptionHandler;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.View;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Standalone MockMvc with mocked services; views are stubbed so their name is what the test asserts. */
abstract class WebTestSupport {
    protected final CurrentUser currentUser = mock(CurrentUser.class);
    protected final SiteSettingsService site = mock(SiteSettingsService.class);
    protected final CartService cart = mock(CartService.class);
    protected final Layout layout = new Layout(currentUser, site, cart, new SessionCart());
    protected final Principal principal = () -> "me@x.io";

    protected WebTestSupport() {
        when(site.get()).thenReturn(SiteSettings.builder().build());
        when(site.featuredFilters()).thenReturn(List.of());
    }

    protected void signIn(AppUser user) { when(currentUser.find(principal)).thenReturn(Optional.of(user)); when(currentUser.require(principal)).thenReturn(user); }

    protected MockMvc mvc(Object controller) {
        return MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new UploadAdvice(), new WebExceptionHandler())
                .setViewResolvers((name, locale) -> name.startsWith("redirect:") ? new RedirectView(name.substring(9)) : (View) (model, request, response) -> response.getWriter().write("view:" + name)).build();
    }
}

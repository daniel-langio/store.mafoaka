package com.mafoaka.store.endpoint.web;

import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.rest.mapper.SiteSettingsMapper;
import com.mafoaka.store.endpoint.rest.model.site.SiteSettings;
import com.mafoaka.store.endpoint.rest.validator.site.SiteSettingsValidator;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.service.SiteSettingsService;
import com.mafoaka.store.service.product.ProductService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Admin only (see SecurityConfig): editor of the top bar and the hero section. */
@Controller
class AdminController {
    private final SiteSettingsService site;
    private final ProductService products;
    private final SiteSettingsValidator validator;
    private final SiteSettingsMapper mapper;
    private final CurrentUser currentUser;
    private final Layout layout;

    AdminController(SiteSettingsService site, ProductService products, SiteSettingsValidator validator, SiteSettingsMapper mapper, CurrentUser currentUser, Layout layout) {
        this.site = site; this.products = products; this.validator = validator; this.mapper = mapper; this.currentUser = currentUser; this.layout = layout;
    }

    @GetMapping("/admin/site")
    String form(Model m, HttpSession s, Principal p) {
        layout.fill(m, s, p);
        m.addAttribute("products", products.list(null));
        return "admin";
    }

    @PostMapping("/admin/site")
    String save(@RequestParam String barText, @RequestParam(defaultValue = "false") boolean barEnabled,
                @RequestParam String heroMode, @RequestParam String heroTitle, @RequestParam String heroSubtitle,
                @RequestParam(required = false) UUID heroProductId, Model m, HttpSession s, Principal p, HttpServletResponse response) {
        SiteSettings settings = new SiteSettings(barEnabled, barText, heroMode, heroTitle, heroSubtitle, heroProductId);
        try {
            validator.validate(settings);
            site.update(currentUser.require(p), mapper.toDomain(settings));
            return "redirect:/admin/site?saved";
        } catch (BadRequestException e) {
            response.setStatus(e.status().value());
            layout.fill(m, s, p);
            m.addAttribute("products", products.list(null));
            m.addAttribute("error", e.getMessage());
            return "admin";
        }
    }
}

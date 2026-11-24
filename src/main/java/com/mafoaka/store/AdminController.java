package com.mafoaka.store;

import java.util.UUID;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

/** ADMIN only (see SecurityConfig): site-wide top bar and hero section editor. */
@Controller
class AdminController {
    private final SiteSettingsRepo settings;
    private final ProductRepo products;
    private final Layout layout;

    AdminController(SiteSettingsRepo settings, ProductRepo products, Layout layout) { this.settings = settings; this.products = products; this.layout = layout; }

    @GetMapping("/admin/site")
    String form(Model m, HttpSession s, Principal p) {
        layout.fill(m, s, p);
        m.addAttribute("products", products.findAll());
        return "admin";
    }

    @PostMapping("/admin/site")
    String save(@RequestParam String barText, @RequestParam(defaultValue = "false") boolean barEnabled,
                @RequestParam String heroMode, @RequestParam String heroTitle, @RequestParam String heroSubtitle,
                @RequestParam(required = false) UUID heroProductId, Model m, HttpSession s, Principal p) {
        barText = barText.trim(); heroTitle = heroTitle.trim(); heroSubtitle = heroSubtitle.trim();
        boolean showcase = "product".equals(heroMode);
        String error = null;
        if (barText.length() > 120) error = "Top bar text is limited to 120 characters.";
        else if (heroTitle.isEmpty() || heroTitle.length() > 80 || heroSubtitle.length() > 80) error = "Hero title is required (max 80); subtitle max 80.";
        else if (showcase && (heroProductId == null || !products.existsById(heroProductId))) error = "Pick a product for the hero.";
        if (error != null) {
            layout.fill(m, s, p);
            m.addAttribute("products", products.findAll());
            m.addAttribute("error", error);
            return "admin";
        }
        SiteSettings st = settings.findById(SiteSettings.ID).orElseGet(SiteSettings::new);
        st.barText = barText; st.barEnabled = barEnabled;
        st.heroProduct = showcase; st.heroTitle = heroTitle; st.heroSubtitle = heroSubtitle; st.heroProductId = showcase ? heroProductId : null;
        settings.save(st);
        return "redirect:/admin/site?saved";
    }
}

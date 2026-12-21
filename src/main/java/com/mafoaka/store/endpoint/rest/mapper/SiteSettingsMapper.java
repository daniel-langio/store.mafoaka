package com.mafoaka.store.endpoint.rest.mapper;

import org.springframework.stereotype.Component;

@Component
public class SiteSettingsMapper {
    public com.mafoaka.store.endpoint.rest.model.site.SiteSettings toRest(com.mafoaka.store.model.site.SiteSettings settings) {
        return new com.mafoaka.store.endpoint.rest.model.site.SiteSettings(settings.barEnabled(), settings.barText(), !settings.heroEnabled() ? "none" : settings.heroProduct() ? "product" : "text",
                settings.heroTitle(), settings.heroSubtitle(), settings.heroProductId());
    }

    public com.mafoaka.store.model.site.SiteSettings toDomain(com.mafoaka.store.endpoint.rest.model.site.SiteSettings settings) {
        boolean showcase = "product".equals(settings.heroMode());
        return com.mafoaka.store.model.site.SiteSettings.builder().barText(settings.barText() == null ? "" : settings.barText().trim())
                .barEnabled(settings.barEnabled()).heroEnabled(!"none".equals(settings.heroMode())).heroProduct(showcase).heroTitle(settings.heroTitle().trim())
                .heroSubtitle(settings.heroSubtitle() == null ? "" : settings.heroSubtitle().trim()).heroProductId(showcase ? settings.heroProductId() : null).build();
    }
}

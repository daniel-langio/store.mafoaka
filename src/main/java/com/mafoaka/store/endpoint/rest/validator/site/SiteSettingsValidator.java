package com.mafoaka.store.endpoint.rest.validator.site;

import com.mafoaka.store.endpoint.rest.model.site.SiteSettings;
import com.mafoaka.store.exception.BadRequestException;
import org.springframework.stereotype.Component;

@Component
public class SiteSettingsValidator {
    public void validate(SiteSettings settings) {
        if (settings == null) throw new BadRequestException("The site settings are required.");
        if (trim(settings.barText()).length() > 120) throw new BadRequestException("Top bar text is limited to 120 characters.");
        if (trim(settings.heroTitle()).isEmpty() || trim(settings.heroTitle()).length() > 80 || trim(settings.heroSubtitle()).length() > 80)
            throw new BadRequestException("Hero title is required (max 80); subtitle max 80.");
        if (!"text".equals(settings.heroMode()) && !"product".equals(settings.heroMode()) && !"none".equals(settings.heroMode()))
            throw new BadRequestException("Hero mode must be text, product or none.");
    }

    private String trim(String text) { return text == null ? "" : text.trim(); }
}

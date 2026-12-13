package com.mafoaka.store.endpoint.rest.controller;

import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.rest.mapper.SiteSettingsMapper;
import com.mafoaka.store.endpoint.rest.model.site.SiteSettings;
import com.mafoaka.store.endpoint.rest.validator.site.SiteSettingsValidator;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.SiteSettingsService;
import java.security.Principal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/site-settings")
public class SiteSettingsController {
    private final SiteSettingsService site;
    private final SiteSettingsMapper mapper;
    private final SiteSettingsValidator validator;
    private final CurrentUser currentUser;

    public SiteSettingsController(SiteSettingsService site, SiteSettingsMapper mapper, SiteSettingsValidator validator, CurrentUser currentUser) {
        this.site = site; this.mapper = mapper; this.validator = validator; this.currentUser = currentUser;
    }

    @GetMapping
    public SiteSettings getSiteSettings() { return mapper.toRest(site.get()); }

    @PutMapping
    public SiteSettings updateSiteSettings(@RequestBody(required = false) SiteSettings settings, Principal principal) {
        AppUser actor = currentUser.require(principal);
        validator.validate(settings);
        return mapper.toRest(site.update(actor, mapper.toDomain(settings)));
    }
}

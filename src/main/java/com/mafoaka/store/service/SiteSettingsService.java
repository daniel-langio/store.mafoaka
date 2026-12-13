package com.mafoaka.store.service;

import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.model.site.FeaturedFilter;
import com.mafoaka.store.model.site.SiteSettings;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.repository.FeaturedFilterRepository;
import com.mafoaka.store.repository.ProductRepository;
import com.mafoaka.store.repository.SiteSettingsRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class SiteSettingsService {
    private final SiteSettingsRepository settings;
    private final FeaturedFilterRepository filters;
    private final ProductRepository products;

    SiteSettingsService(SiteSettingsRepository settings, FeaturedFilterRepository filters, ProductRepository products) {
        this.settings = settings; this.filters = filters; this.products = products;
    }

    public SiteSettings get() { return settings.find().orElseGet(() -> SiteSettings.builder().build()); }

    public List<FeaturedFilter> featuredFilters() { return filters.findAllByPosition(); }

    /** Replaces the top bar and the hero section; admins only. */
    public SiteSettings update(AppUser actor, SiteSettings desired) {
        if (!actor.admin()) throw new ForbiddenException("Only an admin can edit the site settings.");
        if (desired.heroProduct() && (desired.heroProductId() == null || !products.existsById(desired.heroProductId())))
            throw new BadRequestException("Pick a product for the hero.");
        return settings.save(desired);
    }
}

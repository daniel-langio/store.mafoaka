package com.mafoaka.store.repository;

import com.mafoaka.store.model.site.SiteSettings;
import java.util.Optional;

public interface SiteSettingsRepository {
    Optional<SiteSettings> find();

    SiteSettings save(SiteSettings settings);
}

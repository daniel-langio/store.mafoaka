package com.mafoaka.store.repository.implementation;

import com.mafoaka.store.model.site.SiteSettings;
import com.mafoaka.store.repository.SiteSettingsRepository;
import com.mafoaka.store.repository.jpa.JpaSiteSettingsRepository;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class SiteSettingsRepositoryImpl implements SiteSettingsRepository {
    private static final long SINGLE_ROW_ID = 1L;
    private final JpaSiteSettingsRepository jpa;

    SiteSettingsRepositoryImpl(JpaSiteSettingsRepository jpa) { this.jpa = jpa; }

    @Override public Optional<SiteSettings> find() { return jpa.findById(SINGLE_ROW_ID); }

    @Override public SiteSettings save(SiteSettings settings) { return jpa.save(settings); }
}

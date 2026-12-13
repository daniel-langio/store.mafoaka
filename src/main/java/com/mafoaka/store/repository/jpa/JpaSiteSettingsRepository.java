package com.mafoaka.store.repository.jpa;

import com.mafoaka.store.model.site.SiteSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaSiteSettingsRepository extends JpaRepository<SiteSettings, Long> { }

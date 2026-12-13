package com.mafoaka.store.endpoint.rest.model.site;

import java.util.UUID;

public record SiteSettings(boolean barEnabled, String barText, String heroMode, String heroTitle, String heroSubtitle, UUID heroProductId) { }

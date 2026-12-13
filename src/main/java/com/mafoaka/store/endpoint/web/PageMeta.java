package com.mafoaka.store.endpoint.web;

/** Description and Open Graph data of a page; imageUrl is null without a cover and a page that is not public is not indexable. */
record PageMeta(String description, String imageUrl, String url, boolean indexable) { }

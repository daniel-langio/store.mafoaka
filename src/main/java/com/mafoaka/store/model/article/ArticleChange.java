package com.mafoaka.store.model.article;

import com.mafoaka.store.model.product.Upload;

/** What an author changes in an article: a new cover replaces the current one, removeCover drops it. */
public record ArticleChange(String title, String category, String body, Upload cover, boolean removeCover, boolean publish) { }

package com.mafoaka.store.model.article;

import java.util.List;

/** The articles of one page, and whether another page follows. */
public record ArticlePage(List<Article> items, boolean hasNext) { }

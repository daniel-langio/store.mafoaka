package com.mafoaka.store.model.article;

import java.util.List;

/** The articles of one page, whether another page follows and how many articles match in all. */
public record ArticlePage(List<Article> items, boolean hasNext, long total) { }

package com.mafoaka.store.endpoint.web;

import com.mafoaka.store.model.article.Article;
import com.mafoaka.store.model.user.AppUser;

/** An article with what a page shows around it. */
record ArticleView(Article article, AppUser author, String excerpt, int readingMinutes, String date, String isoDate) { }

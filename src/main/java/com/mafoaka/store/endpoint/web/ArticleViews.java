package com.mafoaka.store.endpoint.web;

import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.article.Article;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.article.ArticleService;
import com.mafoaka.store.service.user.UserService;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Builds what the article pages show: the author, the excerpt, the reading time and the date. */
@Component
class ArticleViews {
    private final ArticleService articles;
    private final UserService users;
    private final DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH).withZone(ZoneOffset.UTC);

    ArticleViews(ArticleService articles, UserService users) { this.articles = articles; this.users = users; }

    List<ArticleView> of(List<Article> list) {
        var authors = list.stream().map(Article::authorId).distinct().collect(Collectors.toMap(Function.identity(), this::author));
        return list.stream().map(article -> of(article, authors.get(article.authorId()))).toList();
    }

    ArticleView of(Article article, AppUser author) {
        Instant when = article.publishedAt() == null ? article.updatedAt() : article.publishedAt();
        return new ArticleView(article, author, articles.excerpt(article), articles.readingMinutes(article), dateFormat.format(when), when.atZone(ZoneOffset.UTC).toLocalDate().toString());
    }

    AppUser author(String handle) { return users.findByHandle(handle).orElseThrow(() -> new NotFoundException("User " + handle + " does not exist.")); }

    AppUser author(UUID authorId) { return users.findById(authorId).orElseThrow(() -> new NotFoundException("User " + authorId + " does not exist.")); }
}

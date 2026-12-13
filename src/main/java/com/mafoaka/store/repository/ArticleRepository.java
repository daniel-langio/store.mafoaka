package com.mafoaka.store.repository;

import com.mafoaka.store.model.article.Article;
import com.mafoaka.store.model.article.ArticlePage;
import java.util.Optional;
import java.util.UUID;

public interface ArticleRepository {
    Optional<Article> findById(UUID id);

    Article save(Article article);

    /** The published articles, newest publication first; authorId and text are optional and text matches the title or the category, ignoring case; page starts at 1. */
    ArticlePage findPublished(UUID authorId, String text, int page, int pageSize);

    /** Every article of an author whatever its status, most recently changed first. */
    ArticlePage findByAuthorId(UUID authorId, String text, int page, int pageSize);
}

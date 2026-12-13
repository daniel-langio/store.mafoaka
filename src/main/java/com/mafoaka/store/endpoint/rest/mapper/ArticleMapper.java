package com.mafoaka.store.endpoint.rest.mapper;

import com.mafoaka.store.endpoint.rest.model.article.Article;
import com.mafoaka.store.endpoint.rest.model.article.CreateArticle;
import com.mafoaka.store.endpoint.rest.model.article.UpdateArticle;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.model.article.ArticleChange;
import com.mafoaka.store.model.article.ArticleDraft;
import com.mafoaka.store.model.product.Upload;
import java.io.IOException;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class ArticleMapper {
    public ArticleDraft toDomain(CreateArticle article, UUID authorId) {
        return new ArticleDraft(authorId, article.title().trim(), article.category().trim(), article.body().trim(), toDomain(article.cover()), article.publish());
    }

    public ArticleChange toDomain(UpdateArticle article) {
        return new ArticleChange(article.title().trim(), article.category().trim(), article.body().trim(), toDomain(article.cover()), article.removeCover(), article.publish());
    }

    public Article toRest(com.mafoaka.store.model.article.Article article, String excerpt, int readingMinutes) {
        return new Article(article.id(), article.authorId(), article.title(), article.category(), article.body(), excerpt, readingMinutes,
                article.coverKey() == null ? null : "/v1/images/" + article.coverKey() + "/full", article.status().name(), article.createdAt(), article.publishedAt(), article.updatedAt());
    }

    private Upload toDomain(MultipartFile cover) {
        if (cover == null || cover.isEmpty()) return null;
        try { return new Upload(cover.getOriginalFilename(), cover.getBytes()); }
        catch (IOException e) { throw new BadRequestException("That file could not be read."); }
    }
}

package com.mafoaka.store.repository.implementation;

import com.mafoaka.store.model.article.Article;
import com.mafoaka.store.model.article.ArticlePage;
import com.mafoaka.store.model.article.ArticleStatus;
import com.mafoaka.store.repository.ArticleRepository;
import com.mafoaka.store.repository.jpa.JpaArticleRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

@Repository
class ArticleRepositoryImpl implements ArticleRepository {
    private static final int MAX_PAGE_SIZE = 500;
    private final JpaArticleRepository jpa;

    ArticleRepositoryImpl(JpaArticleRepository jpa) { this.jpa = jpa; }

    @Override public Optional<Article> findById(UUID id) { return jpa.findById(id); }

    @Override public Article save(Article article) { return jpa.save(article); }

    @Override
    public ArticlePage findPublished(UUID authorId, String text, int page, int pageSize) {
        Specification<Article> published = (root, query, builder) -> builder.equal(root.get("status"), ArticleStatus.PUBLISHED);
        return page(published.and(by(authorId, text)), PageRequest.of(page - 1, Math.min(pageSize, MAX_PAGE_SIZE), Sort.by(Sort.Direction.DESC, "publishedAt").and(Sort.by("id"))));
    }

    @Override
    public ArticlePage findByAuthorId(UUID authorId, String text, int page, int pageSize) {
        return page(by(authorId, text), PageRequest.of(page - 1, Math.min(pageSize, MAX_PAGE_SIZE), Sort.by(Sort.Direction.DESC, "updatedAt").and(Sort.by("id"))));
    }

    private ArticlePage page(Specification<Article> matching, PageRequest request) {
        Page<Article> found = jpa.findAll(matching, request);
        return new ArticlePage(found.getContent(), found.hasNext(), found.getTotalElements());
    }

    private Specification<Article> by(UUID authorId, String text) {
        Specification<Article> matching = (root, query, builder) -> builder.conjunction();
        if (authorId != null) matching = matching.and((root, query, builder) -> builder.equal(root.get("authorId"), authorId));
        if (text != null) matching = matching.and(titleOrCategoryContaining(text));
        return matching;
    }

    private Specification<Article> titleOrCategoryContaining(String text) {
        String pattern = "%" + text.toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return (root, query, builder) -> builder.or(builder.like(builder.lower(root.get("title")), pattern, '\\'), builder.like(builder.lower(root.get("category")), pattern, '\\'));
    }
}

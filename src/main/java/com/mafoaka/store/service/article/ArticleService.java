package com.mafoaka.store.service.article;

import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.article.Article;
import com.mafoaka.store.model.article.ArticleChange;
import com.mafoaka.store.model.article.ArticleDraft;
import com.mafoaka.store.model.article.ArticlePage;
import com.mafoaka.store.model.article.ArticleStatus;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.repository.ArticleRepository;
import com.mafoaka.store.service.product.ImageStore;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ArticleService {
    private static final int WORDS_PER_MINUTE = 200;
    private static final int EXCERPT_LENGTH = 200;
    private final ArticleRepository articles;
    private final ImageStore imageStore;
    private final MarkdownRenderer markdown;

    ArticleService(ArticleRepository articles, ImageStore imageStore, MarkdownRenderer markdown) {
        this.articles = articles; this.imageStore = imageStore; this.markdown = markdown;
    }

    /** The published articles, or every article of the author when the viewer is the author or an admin. */
    public ArticlePage list(UUID authorId, String text, AppUser viewer, int page, int pageSize) {
        String trimmed = text == null || text.isBlank() ? null : text.trim();
        return authorId != null && viewer != null && (viewer.admin() || viewer.id().equals(authorId))
                ? articles.findByAuthorId(authorId, trimmed, page, pageSize)
                : articles.findPublished(authorId, trimmed, page, pageSize);
    }

    /** An article that is not published does not exist for anyone but its author and the admins. */
    public Article get(UUID articleId, AppUser viewer) {
        Article article = articles.findById(articleId).orElseThrow(() -> new NotFoundException("Article " + articleId + " does not exist."));
        if (article.status() != ArticleStatus.PUBLISHED && !(viewer != null && viewer.admin()) && !isAuthor(article, viewer)) throw new NotFoundException("Article " + articleId + " does not exist.");
        return article;
    }

    public List<Article> moreFromAuthor(Article article, int count) {
        return articles.findPublished(article.authorId(), null, 1, count + 1).items().stream().filter(other -> !other.id().equals(article.id())).limit(count).toList();
    }

    public Article create(ArticleDraft draft) {
        Instant now = Instant.now();
        return articles.save(Article.builder().authorId(draft.authorId()).title(draft.title()).category(draft.category()).body(draft.body())
                .coverKey(draft.cover() == null ? null : imageStore.save(draft.cover())).status(draft.publish() ? ArticleStatus.PUBLISHED : ArticleStatus.DRAFT)
                .createdAt(now).publishedAt(draft.publish() ? now : null).updatedAt(now).build());
    }

    /** The article an author is about to change. */
    public Article getForChange(UUID articleId, AppUser actor) {
        Article article = get(articleId, actor);
        if (!(actor.admin() || isAuthor(article, actor))) throw new ForbiddenException("Only the author or an admin can change this article.");
        return article;
    }

    /** The author or an admin changes an article; publishing keeps the date of the first publication. */
    public Article update(UUID articleId, ArticleChange change, AppUser actor) {
        Article article = getForChange(articleId, actor);
        Instant now = Instant.now();
        String coverKey = change.cover() != null ? imageStore.save(change.cover()) : change.removeCover() ? null : article.coverKey();
        Article saved = articles.save(article.toBuilder().title(change.title()).category(change.category()).body(change.body()).coverKey(coverKey)
                .status(change.publish() ? ArticleStatus.PUBLISHED : article.status())
                .publishedAt(change.publish() && article.publishedAt() == null ? now : article.publishedAt()).updatedAt(now).build());
        if (article.coverKey() != null && !article.coverKey().equals(coverKey)) imageStore.delete(article.coverKey());
        return saved;
    }

    /** Soft delete: the article stays with the status UNPUBLISHED. The author or an admin may. */
    public Article unpublish(UUID articleId, AppUser actor) {
        Article article = get(articleId, actor);
        if (!(actor.admin() || isAuthor(article, actor))) throw new ForbiddenException("Only the author or an admin can unpublish this article.");
        return article.status() == ArticleStatus.UNPUBLISHED ? article : articles.save(article.toBuilder().status(ArticleStatus.UNPUBLISHED).updatedAt(Instant.now()).build());
    }

    public String render(Article article) { return markdown.toHtml(article.body()); }

    public String render(String body) { return markdown.toHtml(body); }

    public String excerpt(Article article) {
        String text = markdown.toText(article.body());
        return text.length() <= EXCERPT_LENGTH ? text : text.substring(0, EXCERPT_LENGTH).stripTrailing() + "…";
    }

    /** Rounded up, at least one minute. */
    public int readingMinutes(Article article) {
        String text = markdown.toText(article.body());
        int words = text.isEmpty() ? 0 : text.split(" ").length;
        return Math.max(1, (words + WORDS_PER_MINUTE - 1) / WORDS_PER_MINUTE);
    }

    private boolean isAuthor(Article article, AppUser user) { return user != null && user.id().equals(article.authorId()); }
}

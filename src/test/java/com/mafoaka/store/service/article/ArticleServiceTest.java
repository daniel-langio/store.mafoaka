package com.mafoaka.store.service.article;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.article.Article;
import com.mafoaka.store.model.article.ArticleChange;
import com.mafoaka.store.model.article.ArticleDraft;
import com.mafoaka.store.model.article.ArticlePage;
import com.mafoaka.store.model.article.ArticleStatus;
import com.mafoaka.store.model.product.Upload;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.model.user.Role;
import com.mafoaka.store.repository.ArticleRepository;
import com.mafoaka.store.service.product.ImageStore;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ArticleServiceTest {
    private final ArticleRepository articles = mock(ArticleRepository.class);
    private final ImageStore imageStore = mock(ImageStore.class);
    private final MarkdownRenderer markdown = mock(MarkdownRenderer.class);
    private final ArticleService service = new ArticleService(articles, imageStore, markdown);

    private AppUser user() { return AppUser.builder().id(randomUUID()).build(); }

    private AppUser admin() { return AppUser.builder().id(randomUUID()).role(Role.ADMIN).build(); }

    private Article article(UUID authorId, ArticleStatus status) {
        Article article = Article.builder().id(randomUUID()).authorId(authorId).title("Linen").category("Fashion").body("body").status(status)
                .publishedAt(status == ArticleStatus.DRAFT ? null : Instant.parse("2026-12-01T00:00:00Z")).build();
        when(articles.findById(article.id())).thenReturn(Optional.of(article));
        when(articles.save(any(Article.class))).thenAnswer(call -> call.getArgument(0));
        return article;
    }

    private Article saved() {
        ArgumentCaptor<Article> saved = ArgumentCaptor.forClass(Article.class);
        verify(articles).save(saved.capture());
        return saved.getValue();
    }

    @Test void listsThePublishedArticlesToEveryoneAndEveryArticleToTheirAuthor() {
        AppUser author = user();
        ArticlePage published = new ArticlePage(List.of(), true, 0), everything = new ArticlePage(List.of(), false, 0);
        when(articles.findPublished(author.id(), "linen", 1, 20)).thenReturn(published);
        when(articles.findPublished(null, null, 2, 5)).thenReturn(published);
        when(articles.findByAuthorId(author.id(), null, 1, 20)).thenReturn(everything);
        assertSame(published, service.list(author.id(), " linen ", user(), 1, 20));
        assertSame(published, service.list(author.id(), "linen", null, 1, 20));
        assertSame(published, service.list(null, " ", author, 2, 5));
        assertSame(everything, service.list(author.id(), "", author, 1, 20));
        assertSame(everything, service.list(author.id(), "", admin(), 1, 20));
    }

    @Test void aPublishedArticleIsPublicAndAnythingElseBelongsToItsAuthor() {
        AppUser author = user();
        Article published = article(author.id(), ArticleStatus.PUBLISHED), draft = article(author.id(), ArticleStatus.DRAFT), unpublished = article(author.id(), ArticleStatus.UNPUBLISHED);
        assertSame(published, service.get(published.id(), null));
        assertSame(draft, service.get(draft.id(), author));
        assertSame(unpublished, service.get(unpublished.id(), author));
        assertThrows(NotFoundException.class, () -> service.get(draft.id(), null));
        assertSame(draft, service.get(draft.id(), admin()));
        assertSame(unpublished, service.get(unpublished.id(), admin()));
        assertThrows(NotFoundException.class, () -> service.get(unpublished.id(), user()));
        UUID missing = randomUUID();
        when(articles.findById(missing)).thenReturn(Optional.empty());
        assertEquals("Article " + missing + " does not exist.", assertThrows(NotFoundException.class, () -> service.get(missing, author)).getMessage());
    }

    @Test void moreFromTheAuthorLeavesOutTheArticleBeingRead() {
        UUID authorId = randomUUID();
        Article current = article(authorId, ArticleStatus.PUBLISHED), first = article(authorId, ArticleStatus.PUBLISHED), second = article(authorId, ArticleStatus.PUBLISHED);
        when(articles.findPublished(authorId, null, 1, 3)).thenReturn(new ArticlePage(List.of(current, first, second), false, 0));
        assertEquals(List.of(first, second), service.moreFromAuthor(current, 2));
    }

    @Test void savesADraftWithItsCover() {
        UUID authorId = randomUUID();
        Upload cover = new Upload("cover.png", new byte[]{1});
        String coverKey = randomUUID().toString();
        when(imageStore.save(cover)).thenReturn(coverKey);
        when(articles.save(any(Article.class))).thenAnswer(call -> call.getArgument(0));
        service.create(new ArticleDraft(authorId, "Linen", "Fashion", "Soft.", cover, false));
        Article draft = saved();
        assertEquals(authorId, draft.authorId());
        assertEquals(coverKey, draft.coverKey());
        assertEquals(ArticleStatus.DRAFT, draft.status());
        assertNull(draft.publishedAt());
    }

    @Test void publishingAtCreationSetsThePublicationDate() {
        when(articles.save(any(Article.class))).thenAnswer(call -> call.getArgument(0));
        service.create(new ArticleDraft(randomUUID(), "Linen", "Fashion", "Soft.", null, true));
        Article published = saved();
        assertEquals(ArticleStatus.PUBLISHED, published.status());
        assertNotNull(published.publishedAt());
        assertNull(published.coverKey());
        verifyNoInteractions(imageStore);
    }

    @Test void theAuthorChangesTheTextAndKeepsTheCoverAndTheStatus() {
        AppUser author = user();
        Article article = article(author.id(), ArticleStatus.DRAFT).toBuilder().coverKey("old").build();
        when(articles.findById(article.id())).thenReturn(Optional.of(article));
        service.update(article.id(), new ArticleChange("New", "Home", "New body", null, false, false), author);
        Article changed = saved();
        assertEquals("New", changed.title());
        assertEquals("Home", changed.category());
        assertEquals("New body", changed.body());
        assertEquals("old", changed.coverKey());
        assertEquals(ArticleStatus.DRAFT, changed.status());
        assertNull(changed.publishedAt());
        verifyNoInteractions(imageStore);
    }

    @Test void aNewCoverReplacesTheOldOneWhichIsDeleted() {
        AppUser author = user();
        Article article = article(author.id(), ArticleStatus.PUBLISHED).toBuilder().coverKey("old").build();
        when(articles.findById(article.id())).thenReturn(Optional.of(article));
        Upload cover = new Upload("new.jpg", new byte[]{2});
        when(imageStore.save(cover)).thenReturn("new");
        service.update(article.id(), new ArticleChange("Linen", "Fashion", "body", cover, false, false), author);
        assertEquals("new", saved().coverKey());
        verify(imageStore).delete("old");
    }

    @Test void removingTheCoverDeletesIt() {
        AppUser author = user();
        Article article = article(author.id(), ArticleStatus.PUBLISHED).toBuilder().coverKey("old").build();
        when(articles.findById(article.id())).thenReturn(Optional.of(article));
        service.update(article.id(), new ArticleChange("Linen", "Fashion", "body", null, true, false), author);
        assertNull(saved().coverKey());
        verify(imageStore).delete("old");
    }

    @Test void publishingADraftSetsTheDateOnceAndRepublishingKeepsIt() {
        AppUser author = user();
        Article draft = article(author.id(), ArticleStatus.DRAFT);
        service.update(draft.id(), new ArticleChange("Linen", "Fashion", "body", null, false, true), author);
        Article published = saved();
        assertEquals(ArticleStatus.PUBLISHED, published.status());
        assertNotNull(published.publishedAt());

        Article unpublished = article(author.id(), ArticleStatus.UNPUBLISHED);
        service.update(unpublished.id(), new ArticleChange("Linen", "Fashion", "body", null, false, true), author);
        ArgumentCaptor<Article> republished = ArgumentCaptor.forClass(Article.class);
        verify(articles, times(2)).save(republished.capture());
        assertEquals(ArticleStatus.PUBLISHED, republished.getValue().status());
        assertEquals(unpublished.publishedAt(), republished.getValue().publishedAt());
    }

    @Test void onlyTheAuthorOrAnAdminChangesAnArticle() {
        AppUser author = user();
        Article published = article(author.id(), ArticleStatus.PUBLISHED), draft = article(author.id(), ArticleStatus.DRAFT);
        ArticleChange change = new ArticleChange("Linen", "Fashion", "body", null, false, false);
        assertEquals("Only the author or an admin can change this article.", assertThrows(ForbiddenException.class, () -> service.update(published.id(), change, user())).getMessage());
        assertThrows(NotFoundException.class, () -> service.update(draft.id(), change, user()));
        verify(articles, never()).save(any(Article.class));
        assertEquals("Soft", service.update(published.id(), new ArticleChange("Soft", "Fashion", "body", null, false, false), admin()).title());
    }

    @Test void theAuthorUnpublishesTheirArticleWithoutDeletingIt() {
        AppUser author = user();
        Article published = article(author.id(), ArticleStatus.PUBLISHED);
        assertEquals(ArticleStatus.UNPUBLISHED, service.unpublish(published.id(), author).status());
        assertEquals(published.id(), saved().id());
    }

    @Test void anAdminUnpublishesSomeoneElsesPublishedArticle() {
        Article published = article(randomUUID(), ArticleStatus.PUBLISHED);
        assertEquals(ArticleStatus.UNPUBLISHED, service.unpublish(published.id(), admin()).status());
    }

    @Test void nobodyElseUnpublishesAnArticle() {
        Article published = article(randomUUID(), ArticleStatus.PUBLISHED), draft = article(randomUUID(), ArticleStatus.DRAFT);
        assertEquals("Only the author or an admin can unpublish this article.", assertThrows(ForbiddenException.class, () -> service.unpublish(published.id(), user())).getMessage());
        assertThrows(NotFoundException.class, () -> service.unpublish(draft.id(), user()));
        verify(articles, never()).save(any(Article.class));
    }

    @Test void anAdminUnpublishesADraftTheyCanSee() {
        Article draft = article(randomUUID(), ArticleStatus.DRAFT);
        assertEquals(ArticleStatus.UNPUBLISHED, service.unpublish(draft.id(), admin()).status());
    }

    @Test void unpublishingAnUnpublishedArticleChangesNothing() {
        AppUser author = user();
        Article unpublished = article(author.id(), ArticleStatus.UNPUBLISHED);
        assertSame(unpublished, service.unpublish(unpublished.id(), author));
        verify(articles, never()).save(any(Article.class));
    }

    @Test void rendersTheMarkdownOfTheArticleOrOfAText() {
        Article article = Article.builder().body("# Title").build();
        when(markdown.toHtml("# Title")).thenReturn("<h1>Title</h1>");
        assertEquals("<h1>Title</h1>", service.render(article));
        assertEquals("<h1>Title</h1>", service.render("# Title"));
    }

    @Test void theExcerptIsTheFirstWordsAndEndsWithAnEllipsisWhenCut() {
        Article article = Article.builder().body("md").build();
        when(markdown.toText("md")).thenReturn("Short text.");
        assertEquals("Short text.", service.excerpt(article));
        String longText = "word ".repeat(100).trim();
        when(markdown.toText("md")).thenReturn(longText);
        String excerpt = service.excerpt(article);
        assertEquals(longText.substring(0, 200).stripTrailing() + "…", excerpt);
        assertTrue(excerpt.length() <= 201);
    }

    @Test void readingTimeIsTwoHundredWordsAMinuteRoundedUpWithAMinimumOfOne() {
        Article article = Article.builder().body("md").build();
        when(markdown.toText("md")).thenReturn("");
        assertEquals(1, service.readingMinutes(article));
        when(markdown.toText("md")).thenReturn("word ".repeat(200).trim());
        assertEquals(1, service.readingMinutes(article));
        when(markdown.toText("md")).thenReturn("word ".repeat(201).trim());
        assertEquals(2, service.readingMinutes(article));
        when(markdown.toText("md")).thenReturn("word ".repeat(1000).trim());
        assertEquals(5, service.readingMinutes(article));
    }
}

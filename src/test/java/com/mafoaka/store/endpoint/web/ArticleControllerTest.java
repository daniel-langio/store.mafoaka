package com.mafoaka.store.endpoint.web;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.mapper.ArticleMapper;
import com.mafoaka.store.endpoint.rest.validator.article.ArticleValidator;
import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.article.Article;
import com.mafoaka.store.model.article.ArticleChange;
import com.mafoaka.store.model.article.ArticleDraft;
import com.mafoaka.store.model.article.ArticlePage;
import com.mafoaka.store.model.article.ArticleStatus;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.model.user.Role;
import com.mafoaka.store.service.article.ArticleService;
import com.mafoaka.store.service.user.UserService;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.MockMvc;

class ArticleControllerTest extends WebTestSupport {
    private static final String BASE_URL = "https://store.mafoaka.site";
    private final ArticleService articles = mock(ArticleService.class);
    private final UserService users = mock(UserService.class);
    private final ArticleController controller = new ArticleController(articles, new ArticleViews(articles, users), new ArticleValidator(), new ArticleMapper(), currentUser, layout, BASE_URL);
    private final MockMvc mvc = mvc(controller);
    private final AppUser me = AppUser.builder().id(randomUUID()).email("me@x.io").displayName("Hery").build();

    /** An author known by handle; returns the path of their page. */
    private String author(UUID authorId) {
        String handle = "author-" + authorId.toString().substring(0, 8);
        when(users.findByHandle(handle)).thenReturn(Optional.of(AppUser.builder().id(authorId).handle(handle).build()));
        return "/u/" + handle;
    }

    private Article article(UUID authorId, ArticleStatus status) {
        Article article = Article.builder().id(randomUUID()).authorId(authorId).title("Linen").category("Fashion").body("Soft.").status(status).build();
        when(users.findById(authorId)).thenReturn(Optional.of(AppUser.builder().id(authorId).displayName("Author").build()));
        when(articles.excerpt(article)).thenReturn("Soft.");
        return article;
    }

    @SuppressWarnings("unchecked")
    private <T> T modelOf(org.springframework.test.web.servlet.ResultActions result, String name) {
        return (T) result.andReturn().getModelAndView().getModel().get(name);
    }

    @Test void theIndexListsTheNewestPublishedArticlesAPageAtATime() throws Exception {
        Article first = article(randomUUID(), ArticleStatus.PUBLISHED);
        when(articles.list(null, null, null, 2, 12)).thenReturn(new ArticlePage(List.of(first), true, 0));
        var result = mvc.perform(get("/articles").param("page", "2")).andExpect(content().string("view:articles")).andExpect(model().attribute("page", 2))
                .andExpect(model().attribute("hasNext", true)).andExpect(model().attribute("section", "articles"));
        List<ArticleView> items = modelOf(result, "items");
        assertEquals(first, items.get(0).article());
    }

    @Test void thePageNumberNeverGoesBelowOne() throws Exception {
        when(articles.list(null, null, null, 1, 12)).thenReturn(new ArticlePage(List.of(), false, 0));
        mvc.perform(get("/articles").param("page", "-4")).andExpect(model().attribute("page", 1)).andExpect(model().attribute("hasNext", false));
    }

    @Test void aGuestReadsAPublishedArticleWithItsMetaData() throws Exception {
        Article published = article(randomUUID(), ArticleStatus.PUBLISHED).toBuilder().coverKey("k1").build();
        when(articles.get(published.id(), null)).thenReturn(published);
        when(articles.render(published)).thenReturn("<p>Soft.</p>");
        when(articles.moreFromAuthor(published, 3)).thenReturn(List.of());
        when(articles.excerpt(published)).thenReturn("Soft.");
        mvc.perform(get("/articles/" + published.id())).andExpect(content().string("view:article")).andExpect(model().attribute("html", "<p>Soft.</p>"))
                .andExpect(model().attribute("mine", false)).andExpect(model().attribute("canEdit", false)).andExpect(model().attribute("canUnpublish", false))
                .andExpect(model().attribute("meta", new PageMeta("Soft.", BASE_URL + "/img/k1/full", BASE_URL + "/articles/" + published.id(), true)));
    }

    @Test void theAuthorReadsTheirDraftWhichSearchEnginesAreAskedToSkip() throws Exception {
        signIn(me);
        Article draft = article(me.id(), ArticleStatus.DRAFT);
        when(articles.get(draft.id(), me)).thenReturn(draft);
        when(articles.moreFromAuthor(draft, 3)).thenReturn(List.of());
        mvc.perform(get("/articles/" + draft.id()).principal(principal)).andExpect(model().attribute("mine", true)).andExpect(model().attribute("canEdit", true)).andExpect(model().attribute("canUnpublish", true))
                .andExpect(model().attribute("meta", new PageMeta("Soft.", null, BASE_URL + "/articles/" + draft.id(), false)));
    }

    @Test void anAdminMayEditAndUnpublishAPublishedArticle() throws Exception {
        AppUser admin = AppUser.builder().id(randomUUID()).email("me@x.io").role(Role.ADMIN).build();
        signIn(admin);
        Article published = article(randomUUID(), ArticleStatus.PUBLISHED);
        when(articles.get(published.id(), admin)).thenReturn(published);
        when(articles.moreFromAuthor(published, 3)).thenReturn(List.of());
        mvc.perform(get("/articles/" + published.id()).principal(principal)).andExpect(model().attribute("mine", false)).andExpect(model().attribute("canEdit", true)).andExpect(model().attribute("canUnpublish", true));
    }

    @Test void anAdminReadsSomeoneElsesDraftWhichIsNotIndexable() throws Exception {
        AppUser admin = AppUser.builder().id(randomUUID()).email("me@x.io").role(Role.ADMIN).build();
        signIn(admin);
        Article draft = article(randomUUID(), ArticleStatus.DRAFT);
        when(articles.get(draft.id(), admin)).thenReturn(draft);
        when(articles.moreFromAuthor(draft, 3)).thenReturn(List.of());
        mvc.perform(get("/articles/" + draft.id()).principal(principal)).andExpect(status().isOk()).andExpect(model().attribute("mine", false))
                .andExpect(model().attribute("canEdit", true)).andExpect(model().attribute("canUnpublish", true));
    }

    @Test void anotherUserCannotEditOrUnpublish() throws Exception {
        signIn(me);
        Article published = article(randomUUID(), ArticleStatus.PUBLISHED);
        when(articles.get(published.id(), me)).thenReturn(published);
        when(articles.moreFromAuthor(published, 3)).thenReturn(List.of());
        mvc.perform(get("/articles/" + published.id()).principal(principal)).andExpect(model().attribute("canEdit", false)).andExpect(model().attribute("canUnpublish", false));
    }

    @Test void anUnpublishedArticleCannotBeUnpublishedAgain() throws Exception {
        signIn(me);
        Article unpublished = article(me.id(), ArticleStatus.UNPUBLISHED);
        when(articles.get(unpublished.id(), me)).thenReturn(unpublished);
        when(articles.moreFromAuthor(unpublished, 3)).thenReturn(List.of());
        mvc.perform(get("/articles/" + unpublished.id()).principal(principal)).andExpect(model().attribute("canUnpublish", false));
    }

    @Test void anArticleHiddenFromTheReaderIsNotFound() throws Exception {
        UUID id = randomUUID();
        when(articles.get(id, null)).thenThrow(new NotFoundException("Article " + id + " does not exist."));
        mvc.perform(get("/articles/" + id)).andExpect(status().isNotFound());
    }

    @Test void theEditorOpensEmptyToWriteAndFilledToEdit() throws Exception {
        signIn(me);
        mvc.perform(get("/articles/new").principal(principal)).andExpect(content().string("view:article-form")).andExpect(model().attributeDoesNotExist("article"));
        Article draft = article(me.id(), ArticleStatus.DRAFT);
        when(articles.getForChange(draft.id(), me)).thenReturn(draft);
        mvc.perform(get("/articles/" + draft.id() + "/edit").principal(principal)).andExpect(content().string("view:article-form"))
                .andExpect(model().attribute("article", draft)).andExpect(model().attribute("title", "Linen")).andExpect(model().attribute("category", "Fashion"))
                .andExpect(model().attribute("body", "Soft."));
    }

    @Test void onlyTheAuthorOpensTheEditor() throws Exception {
        signIn(me);
        UUID id = randomUUID();
        when(articles.getForChange(id, me)).thenThrow(new ForbiddenException("Only the author or an admin can change this article."));
        mvc.perform(get("/articles/" + id + "/edit").principal(principal)).andExpect(status().isForbidden());
    }

    @Test void savingADraftOrPublishingRedirectsToTheArticle() throws Exception {
        signIn(me);
        Article saved = article(me.id(), ArticleStatus.PUBLISHED);
        when(articles.create(any(ArticleDraft.class))).thenReturn(saved);
        mvc.perform(multipart("/articles").param("title", " Linen ").param("category", "Fashion").param("body", "Soft.").param("publish", "true").principal(principal))
                .andExpect(redirectedUrl("/articles/" + saved.id()));
        ArgumentCaptor<ArticleDraft> draft = ArgumentCaptor.forClass(ArticleDraft.class);
        verify(articles).create(draft.capture());
        assertEquals(me.id(), draft.getValue().authorId());
        assertEquals("Linen", draft.getValue().title());
        assertTrue(draft.getValue().publish());
    }

    @Test void anInvalidOrUnstorableArticleKeepsTheValuesAndShowsTheError() throws Exception {
        signIn(me);
        mvc.perform(multipart("/articles").param("title", " ").param("category", " Fashion ").param("body", "Soft.").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(content().string("view:article-form")).andExpect(model().attribute("error", "Title must be 1-120 characters."))
                .andExpect(model().attribute("category", "Fashion")).andExpect(model().attribute("body", "Soft."));
        when(articles.create(any(ArticleDraft.class))).thenThrow(new BadGatewayException("Could not store the photo, try again later."));
        mvc.perform(multipart("/articles").param("title", "Linen").param("category", "Fashion").param("body", "Soft.").principal(principal))
                .andExpect(status().isBadGateway()).andExpect(model().attribute("error", "Could not store the photo, try again later."));
    }

    @Test void updatingAnArticleRedirectsToIt() throws Exception {
        signIn(me);
        Article saved = article(me.id(), ArticleStatus.PUBLISHED);
        when(articles.update(eq(saved.id()), any(ArticleChange.class), eq(me))).thenReturn(saved);
        mvc.perform(multipart("/articles/" + saved.id()).param("title", "Linen").param("category", "Fashion").param("body", "Soft.").param("removeCover", "true").principal(principal))
                .andExpect(redirectedUrl("/articles/" + saved.id()));
        ArgumentCaptor<ArticleChange> change = ArgumentCaptor.forClass(ArticleChange.class);
        verify(articles).update(eq(saved.id()), change.capture(), eq(me));
        assertTrue(change.getValue().removeCover());
        assertFalse(change.getValue().publish());
    }

    @Test void anInvalidUpdateReopensTheEditorOnTheArticle() throws Exception {
        signIn(me);
        Article draft = article(me.id(), ArticleStatus.DRAFT);
        when(articles.getForChange(draft.id(), me)).thenReturn(draft);
        mvc.perform(multipart("/articles/" + draft.id()).param("title", "").param("category", "Fashion").param("body", "Soft.").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(content().string("view:article-form")).andExpect(model().attribute("article", draft)).andExpect(model().attribute("error", "Title must be 1-120 characters."));
    }

    @Test void theAuthorUnpublishesAndLandsOnTheirArticlesWhileAnAdminLandsOnTheIndex() throws Exception {
        signIn(me);
        Article own = article(me.id(), ArticleStatus.UNPUBLISHED), others = article(randomUUID(), ArticleStatus.UNPUBLISHED);
        when(articles.unpublish(own.id(), me)).thenReturn(own);
        when(articles.unpublish(others.id(), me)).thenReturn(others);
        mvc.perform(post("/articles/" + own.id() + "/unpublish").principal(principal)).andExpect(redirectedUrl("/profile?tab=articles"));
        mvc.perform(post("/articles/" + others.id() + "/unpublish").principal(principal)).andExpect(redirectedUrl("/articles"));
    }

    @Test void thePreviewReturnsTheRenderedMarkdown() throws Exception {
        when(articles.render("## Hi")).thenReturn("<h2>Hi</h2>");
        mvc.perform(post("/articles/preview").param("body", "## Hi")).andExpect(content().string("view:fragments :: articlePreview(html=${html})"))
                .andExpect(model().attribute("html", "<h2>Hi</h2>"));
    }

    @Test void theArticlesTabOfAUserPageListsTheirArticlesAndKeepsTheQuery() throws Exception {
        UUID ownerId = randomUUID();
        String ownerPath = author(ownerId);
        Article first = article(ownerId, ArticleStatus.PUBLISHED);
        when(articles.list(ownerId, "lin", null, 1, 12)).thenReturn(new ArticlePage(List.of(first), false, 0));
        var result = mvc.perform(get(ownerPath).param("tab", "articles").param("q", " lin ")).andExpect(content().string("view:profile"))
                .andExpect(model().attribute("tab", "articles")).andExpect(model().attribute("noun", "article")).andExpect(model().attribute("mine", false))
                .andExpect(model().attribute("q", "lin")).andExpect(model().attribute("userPath", ownerPath)).andExpect(model().attribute("searchPath", ownerPath + "?tab=articles"))
                .andExpect(model().attribute("favorites", List.of()));
        List<ArticleView> items = modelOf(result, "items");
        assertEquals(first, items.get(0).article());
    }

    @Test void theArticlesTabIsPaginatedWithTheQueryKeptInThePagerLinks() throws Exception {
        UUID ownerId = randomUUID();
        String ownerPath = author(ownerId);
        Article second = article(ownerId, ArticleStatus.PUBLISHED);
        when(articles.list(ownerId, "lin ea", null, 2, 5)).thenReturn(new ArticlePage(List.of(second), true, 13));
        mvc.perform(get(ownerPath).param("tab", "articles").param("q", "lin ea").param("page", "2").param("pageSize", "5"))
                .andExpect(model().attribute("total", 13L)).andExpect(model().attribute("page", 2)).andExpect(model().attribute("pages", 3))
                .andExpect(model().attribute("prevUrl", ownerPath + "?tab=articles&q=lin%20ea&pageSize=5&page=1"))
                .andExpect(model().attribute("nextUrl", ownerPath + "?tab=articles&q=lin%20ea&pageSize=5&page=3"));
    }

    @Test void theDefaultPageSizeStaysOutOfThePagerLinks() throws Exception {
        UUID ownerId = randomUUID();
        String ownerPath = author(ownerId);
        when(users.findById(ownerId)).thenReturn(Optional.of(AppUser.builder().id(ownerId).build()));
        when(articles.list(ownerId, "", null, 1, 12)).thenReturn(new ArticlePage(List.of(), true, 30));
        mvc.perform(get(ownerPath).param("tab", "articles")).andExpect(model().attribute("pages", 3)).andExpect(model().attribute("prevUrl", (Object) null))
                .andExpect(model().attribute("nextUrl", ownerPath + "?tab=articles&page=2"));
    }

    @Test void aPageBeyondTheLastIsClampedToTheLastPage() throws Exception {
        UUID ownerId = randomUUID();
        String ownerPath = author(ownerId);
        when(users.findById(ownerId)).thenReturn(Optional.of(AppUser.builder().id(ownerId).build()));
        when(articles.list(ownerId, "", null, 9, 12)).thenReturn(new ArticlePage(List.of(), false, 30));
        when(articles.list(ownerId, "", null, 3, 12)).thenReturn(new ArticlePage(List.of(), false, 30));
        mvc.perform(get(ownerPath).param("tab", "articles").param("page", "9")).andExpect(model().attribute("page", 3))
                .andExpect(model().attribute("nextUrl", (Object) null)).andExpect(model().attribute("prevUrl", ownerPath + "?tab=articles&page=2"));
    }

    @Test void aBadPageOrPageSizeIsClampedInsteadOfFailing() throws Exception {
        UUID ownerId = randomUUID();
        String ownerPath = author(ownerId);
        when(users.findById(ownerId)).thenReturn(Optional.of(AppUser.builder().id(ownerId).build()));
        when(articles.list(ownerId, "", null, 1, 1)).thenReturn(new ArticlePage(List.of(), true, 2));
        when(articles.list(ownerId, "", null, 1, 500)).thenReturn(new ArticlePage(List.of(), false, 2));
        mvc.perform(get(ownerPath).param("tab", "articles").param("page", "-3").param("pageSize", "0")).andExpect(status().isOk()).andExpect(model().attribute("page", 1))
                .andExpect(model().attribute("pages", 2));
        mvc.perform(get(ownerPath).param("tab", "articles").param("pageSize", "9999")).andExpect(status().isOk()).andExpect(model().attribute("pages", 1));
    }

    @Test void theArticlesTabOfMyOwnProfileIncludesMyDrafts() throws Exception {
        signIn(me);
        when(users.findById(me.id())).thenReturn(Optional.of(me));
        when(articles.list(me.id(), "", me, 1, 12)).thenReturn(new ArticlePage(List.of(), false, 0));
        mvc.perform(get("/profile").param("tab", "articles").principal(principal)).andExpect(content().string("view:profile")).andExpect(model().attribute("mine", true))
                .andExpect(model().attribute("userPath", "/profile"));
    }

    @Test void theHtmxSearchOfTheArticlesTabReturnsOnlyTheGridFragment() throws Exception {
        UUID ownerId = randomUUID();
        String ownerPath = author(ownerId);
        when(users.findById(ownerId)).thenReturn(Optional.of(AppUser.builder().id(ownerId).build()));
        when(articles.list(ownerId, "lin", null, 1, 12)).thenReturn(new ArticlePage(List.of(), false, 0));
        when(articles.list(ownerId, "", null, 1, 12)).thenReturn(new ArticlePage(List.of(), false, 0));
        mvc.perform(get(ownerPath).param("tab", "articles").param("q", "lin").header("HX-Request", "true"))
                .andExpect(content().string("view:fragments :: userArticles(items=${items},oob=true)")).andExpect(model().attribute("noun", "article"));
        mvc.perform(get(ownerPath).param("tab", "articles").header("HX-Request", "true").header("HX-History-Restore-Request", "true")).andExpect(content().string("view:profile"));
        signIn(me);
        when(users.findById(me.id())).thenReturn(Optional.of(me));
        when(articles.list(me.id(), "", me, 1, 12)).thenReturn(new ArticlePage(List.of(), false, 0));
        mvc.perform(get("/profile").param("tab", "articles").header("HX-Request", "true").principal(principal))
                .andExpect(content().string("view:fragments :: userArticles(items=${items},oob=true)")).andExpect(model().attribute("mine", true));
    }

    @Test void aTabSwitchToArticlesReturnsThePanelFragmentWithAnHtmxRequestAndTheFullPageWithout() throws Exception {
        UUID ownerId = randomUUID();
        String ownerPath = author(ownerId);
        when(users.findById(ownerId)).thenReturn(Optional.of(AppUser.builder().id(ownerId).build()));
        when(articles.list(ownerId, "", null, 1, 12)).thenReturn(new ArticlePage(List.of(), false, 0));
        mvc.perform(get(ownerPath).param("tab", "articles").header("HX-Request", "true").header("HX-Target", "panel"))
                .andExpect(content().string("view:fragments :: userPanelSwap")).andExpect(model().attribute("tab", "articles")).andExpect(model().attribute("noun", "article"))
                .andExpect(model().attribute("searchPath", ownerPath + "?tab=articles"));
        mvc.perform(get(ownerPath).param("tab", "articles")).andExpect(content().string("view:profile"));
        mvc.perform(get(ownerPath).param("tab", "articles").header("HX-Request", "true").header("HX-Target", "panel").header("HX-History-Restore-Request", "true"))
                .andExpect(content().string("view:profile"));
        signIn(me);
        when(users.findById(me.id())).thenReturn(Optional.of(me));
        when(articles.list(me.id(), "", me, 1, 12)).thenReturn(new ArticlePage(List.of(), false, 0));
        mvc.perform(get("/profile").param("tab", "articles").header("HX-Request", "true").header("HX-Target", "panel").principal(principal))
                .andExpect(content().string("view:fragments :: userPanelSwap")).andExpect(model().attribute("mine", true));
    }

    @Test void anUploadTooLargeReturnsToTheEditor() {
        assertEquals("redirect:/articles/new?toolarge", controller.tooBig());
    }
}

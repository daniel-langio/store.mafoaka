package com.mafoaka.store.endpoint.rest.controller;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.mapper.ArticleMapper;
import com.mafoaka.store.endpoint.rest.validator.PageValidator;
import com.mafoaka.store.endpoint.rest.validator.article.ArticleValidator;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.article.Article;
import com.mafoaka.store.model.article.ArticleChange;
import com.mafoaka.store.model.article.ArticleDraft;
import com.mafoaka.store.model.article.ArticlePage;
import com.mafoaka.store.model.article.ArticleStatus;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.article.ArticleService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

class ArticlesControllerTest extends RestTestSupport {
    private final ArticleService articles = mock(ArticleService.class);
    private final MockMvc mvc = mvc(new ArticlesController(articles, new ArticleMapper(), new ArticleValidator(), new PageValidator(), currentUser));
    private final AppUser author = AppUser.builder().id(randomUUID()).build();

    private Article article(UUID id, ArticleStatus status) {
        Article article = Article.builder().id(id).authorId(author.id()).title("Linen").category("Fashion").body("Soft.").status(status).build();
        when(articles.excerpt(article)).thenReturn("Soft.");
        when(articles.readingMinutes(article)).thenReturn(1);
        return article;
    }

    @Test void listsAPageOfPublishedArticlesForAGuest() throws Exception {
        UUID id = randomUUID(), authorId = randomUUID();
        Article listed = article(id, ArticleStatus.PUBLISHED);
        when(articles.list(authorId, "lin", null, 2, 5)).thenReturn(new ArticlePage(List.of(listed), false, 0));
        mvc.perform(get("/v1/articles").param("page", "2").param("pageSize", "5").param("authorId", authorId.toString()).param("q", "lin"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id.toString())).andExpect(jsonPath("$[0].excerpt").value("Soft."))
                .andExpect(jsonPath("$[0].readingMinutes").value(1)).andExpect(jsonPath("$[0].status").value("PUBLISHED"));
    }

    @Test void listPassesTheSignedInViewerAndRefusesAnInvalidPage() throws Exception {
        signIn(author);
        Article draft = article(randomUUID(), ArticleStatus.DRAFT);
        when(articles.list(author.id(), null, author, 1, 20)).thenReturn(new ArticlePage(List.of(draft), false, 0));
        mvc.perform(get("/v1/articles").param("authorId", author.id().toString()).principal(principal)).andExpect(status().isOk()).andExpect(jsonPath("$[0].status").value("DRAFT"));
        mvc.perform(get("/v1/articles").param("page", "0")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("page must be at least 1."));
        mvc.perform(get("/v1/articles").param("pageSize", "501")).andExpect(status().isBadRequest());
        mvc.perform(get("/v1/articles").param("authorId", "nope")).andExpect(status().isBadRequest());
    }

    @Test void getsAnArticleOrTheErrorModelWhenItIsHiddenFromTheCaller() throws Exception {
        UUID id = randomUUID(), hidden = randomUUID();
        Article published = article(id, ArticleStatus.PUBLISHED);
        when(articles.get(id, null)).thenReturn(published);
        when(articles.get(hidden, null)).thenThrow(new NotFoundException("Article " + hidden + " does not exist."));
        mvc.perform(get("/v1/articles/" + id)).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Linen"));
        mvc.perform(get("/v1/articles/" + hidden)).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Article " + hidden + " does not exist."));
    }

    @Test void anAuthorReadsTheirDraft() throws Exception {
        UUID id = randomUUID();
        signIn(author);
        Article draft = article(id, ArticleStatus.DRAFT);
        when(articles.get(id, author)).thenReturn(draft);
        mvc.perform(get("/v1/articles/" + id).principal(principal)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test void createsAnArticleAsTheSignedInUser() throws Exception {
        UUID id = randomUUID();
        signIn(author);
        Article created = article(id, ArticleStatus.PUBLISHED);
        when(articles.create(any(ArticleDraft.class))).thenReturn(created);
        mvc.perform(multipart("/v1/articles").file(new MockMultipartFile("cover", "c.png", "image/png", new byte[]{1}))
                .param("title", "Linen").param("category", "Fashion").param("body", "Soft.").param("publish", "true").principal(principal))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(id.toString()));
        ArgumentCaptor<ArticleDraft> draft = ArgumentCaptor.forClass(ArticleDraft.class);
        verify(articles).create(draft.capture());
        assertEquals(author.id(), draft.getValue().authorId());
        assertEquals(true, draft.getValue().publish());
    }

    @Test void createRefusesAGuestAndAnInvalidArticle() throws Exception {
        mvc.perform(multipart("/v1/articles").param("title", "Linen")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        signIn(author);
        mvc.perform(multipart("/v1/articles").param("title", "").param("category", "Fashion").param("body", "Soft.").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Title must be 1-120 characters."));
        verify(articles, never()).create(any());
    }

    @Test void updatesAnArticleAsItsAuthor() throws Exception {
        UUID id = randomUUID();
        signIn(author);
        Article changed = article(id, ArticleStatus.PUBLISHED);
        when(articles.update(eq(id), any(ArticleChange.class), eq(author))).thenReturn(changed);
        mvc.perform(multipart("/v1/articles/" + id).with(request -> { request.setMethod("PUT"); return request; })
                .param("title", "Linen").param("category", "Fashion").param("body", "Soft.").param("publish", "true").param("removeCover", "true").principal(principal))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id.toString()));
        ArgumentCaptor<ArticleChange> change = ArgumentCaptor.forClass(ArticleChange.class);
        verify(articles).update(eq(id), change.capture(), eq(author));
        assertEquals(true, change.getValue().removeCover());
        assertEquals(true, change.getValue().publish());
    }

    @Test void updateRefusesAGuestAnotherUserAndAnInvalidArticle() throws Exception {
        UUID id = randomUUID();
        mvc.perform(multipart("/v1/articles/" + id).with(request -> { request.setMethod("PUT"); return request; })).andExpect(status().isUnauthorized());
        signIn(author);
        mvc.perform(multipart("/v1/articles/" + id).with(request -> { request.setMethod("PUT"); return request; }).param("title", "Linen").param("category", "").param("body", "x").principal(principal))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Category must be 1-40 characters."));
        when(articles.update(eq(id), any(ArticleChange.class), eq(author))).thenThrow(new ForbiddenException("Only the author or an admin can change this article."));
        mvc.perform(multipart("/v1/articles/" + id).with(request -> { request.setMethod("PUT"); return request; }).param("title", "Linen").param("category", "Fashion").param("body", "x").principal(principal))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("Only the author or an admin can change this article."));
    }

    @Test void deleteUnpublishesAndReturnsTheArticle() throws Exception {
        UUID id = randomUUID();
        signIn(author);
        Article unpublished = article(id, ArticleStatus.UNPUBLISHED);
        when(articles.unpublish(id, author)).thenReturn(unpublished);
        mvc.perform(delete("/v1/articles/" + id).principal(principal)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UNPUBLISHED"));
    }

    @Test void deleteRefusesAGuestAndSomeoneWhoIsNotTheAuthor() throws Exception {
        UUID id = randomUUID();
        mvc.perform(delete("/v1/articles/" + id)).andExpect(status().isUnauthorized());
        signIn(author);
        when(articles.unpublish(id, author)).thenThrow(new ForbiddenException("Only the author or an admin can unpublish this article."));
        mvc.perform(delete("/v1/articles/" + id).principal(principal)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only the author or an admin can unpublish this article."));
    }
}

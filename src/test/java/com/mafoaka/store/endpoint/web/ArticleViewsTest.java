package com.mafoaka.store.endpoint.web;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.article.Article;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.article.ArticleService;
import com.mafoaka.store.service.user.UserService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ArticleViewsTest {
    private final ArticleService articles = mock(ArticleService.class);
    private final UserService users = mock(UserService.class);
    private final ArticleViews views = new ArticleViews(articles, users);

    @Test void aViewCarriesTheAuthorTheExcerptTheReadingTimeAndThePublicationDate() {
        AppUser author = AppUser.builder().id(randomUUID()).displayName("Hery").build();
        Article article = Article.builder().id(randomUUID()).authorId(author.id()).publishedAt(Instant.parse("2026-12-05T23:30:00Z")).updatedAt(Instant.parse("2026-12-20T00:00:00Z")).build();
        when(articles.excerpt(article)).thenReturn("Soft.");
        when(articles.readingMinutes(article)).thenReturn(4);
        ArticleView view = views.of(article, author);
        assertEquals(new ArticleView(article, author, "Soft.", 4, "5 December 2026", "2026-12-05"), view);
    }

    @Test void aDraftShowsTheDateOfItsLastChange() {
        Article draft = Article.builder().authorId(randomUUID()).updatedAt(Instant.parse("2026-01-02T10:00:00Z")).build();
        ArticleView view = views.of(draft, AppUser.builder().build());
        assertEquals("2 January 2026", view.date());
        assertEquals("2026-01-02", view.isoDate());
    }

    @Test void looksUpEachAuthorOnceForAList() {
        AppUser first = AppUser.builder().id(randomUUID()).displayName("Hery").build(), second = AppUser.builder().id(randomUUID()).displayName("Lalao").build();
        Article a = Article.builder().authorId(first.id()).build(), b = Article.builder().authorId(second.id()).build(), c = Article.builder().authorId(first.id()).build();
        when(users.findById(first.id())).thenReturn(Optional.of(first));
        when(users.findById(second.id())).thenReturn(Optional.of(second));
        List<ArticleView> found = views.of(List.of(a, b, c));
        assertEquals(List.of(first, second, first), found.stream().map(ArticleView::author).toList());
        verify(users, times(1)).findById(first.id());
    }

    @Test void anAuthorThatDoesNotExistIsNotFound() {
        UUID missing = randomUUID();
        when(users.findById(missing)).thenReturn(Optional.empty());
        assertEquals("User " + missing + " does not exist.", assertThrows(NotFoundException.class, () -> views.author(missing)).getMessage());
    }

    @Test void anAuthorIsFoundByHandleAndAnUnknownHandleIsNotFound() {
        AppUser author = AppUser.builder().id(randomUUID()).handle("ana").build();
        when(users.findByHandle("ana")).thenReturn(Optional.of(author));
        assertEquals(author, views.author("ana"));
        when(users.findByHandle("nobody")).thenReturn(Optional.empty());
        assertEquals("User nobody does not exist.", assertThrows(NotFoundException.class, () -> views.author("nobody")).getMessage());
    }
}

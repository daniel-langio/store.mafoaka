package com.mafoaka.store.repository.implementation;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyChar;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.mafoaka.store.model.article.Article;
import com.mafoaka.store.model.article.ArticlePage;
import com.mafoaka.store.model.article.ArticleStatus;
import com.mafoaka.store.repository.jpa.JpaArticleRepository;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

class ArticleRepositoryImplTest {
    private final JpaArticleRepository jpa = mock(JpaArticleRepository.class);
    private final ArticleRepositoryImpl repository = new ArticleRepositoryImpl(jpa);
    private final Article article = Article.builder().id(randomUUID()).build();

    private CriteriaBuilder apply(Specification<Article> specification) {
        Root<Article> root = mock(Root.class);
        CriteriaBuilder builder = mock(CriteriaBuilder.class);
        Predicate predicate = mock(Predicate.class);
        when(builder.conjunction()).thenReturn(predicate);
        when(builder.and(any(Predicate.class), any(Predicate.class))).thenReturn(predicate);
        when(root.get(any(String.class))).thenReturn(mock(Path.class));
        specification.toPredicate(root, mock(CriteriaQuery.class), builder);
        return builder;
    }

    @Test void delegatesTheLookupAndTheSave() {
        when(jpa.findById(article.id())).thenReturn(Optional.of(article));
        when(jpa.save(article)).thenReturn(article);
        assertEquals(Optional.of(article), repository.findById(article.id()));
        assertSame(article, repository.save(article));
    }

    @Test void thePublishedPageIsBoundedNewestPublicationFirstAndFiltered() {
        UUID authorId = randomUUID();
        when(jpa.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(article), PageRequest.of(1, 1), 5));
        ArticlePage page = repository.findPublished(authorId, "50%_", 2, 1000);
        assertEquals(List.of(article), page.items());
        assertTrue(page.hasNext());
        assertEquals(5, page.total());
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        ArgumentCaptor<Specification<Article>> specification = ArgumentCaptor.forClass(Specification.class);
        verify(jpa).findAll(specification.capture(), pageable.capture());
        assertEquals(1, pageable.getValue().getPageNumber());
        assertEquals(500, pageable.getValue().getPageSize());
        assertEquals("publishedAt: DESC,id: ASC", pageable.getValue().getSort().toString());
        CriteriaBuilder builder = apply(specification.getValue());
        verify(builder).equal(any(), eq(ArticleStatus.PUBLISHED));
        verify(builder).equal(any(), eq(authorId));
        verify(builder, times(2)).like(any(), eq("%50\\%\\_%"), eq('\\'));
    }

    @Test void theAuthorPageHasEveryStatusMostRecentlyChangedFirst() {
        when(jpa.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(article)));
        UUID authorId = randomUUID();
        ArticlePage page = repository.findByAuthorId(authorId, null, 1, 20);
        assertFalse(page.hasNext());
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        ArgumentCaptor<Specification<Article>> specification = ArgumentCaptor.forClass(Specification.class);
        verify(jpa).findAll(specification.capture(), pageable.capture());
        assertEquals("updatedAt: DESC,id: ASC", pageable.getValue().getSort().toString());
        CriteriaBuilder builder = apply(specification.getValue());
        verify(builder).equal(any(), eq(authorId));
        verify(builder, never()).like(any(), any(String.class), anyChar());
    }

    @Test void withoutFiltersAPublishedPageMatchesEveryPublishedArticle() {
        when(jpa.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));
        assertEquals(List.of(), repository.findPublished(null, null, 1, 20).items());
    }
}

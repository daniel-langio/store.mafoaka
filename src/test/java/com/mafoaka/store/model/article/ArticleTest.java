package com.mafoaka.store.model.article;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ArticleTest {
    @Test void theCoverUrlsPointToTheImageRoute() {
        String key = randomUUID().toString();
        Article article = Article.builder().coverKey(key).build();
        assertEquals("/img/" + key + "/thumb", article.thumbUrl());
        assertEquals("/img/" + key + "/full", article.fullUrl());
        assertNull(Article.builder().build().thumbUrl());
        assertNull(Article.builder().build().fullUrl());
    }

    @Test void aNewArticleIsADraftAndEqualityFollowsTheId() {
        var id = randomUUID();
        assertEquals(ArticleStatus.DRAFT, Article.builder().build().status());
        assertEquals(Article.builder().id(id).title("a").build(), Article.builder().id(id).title("b").build());
        assertNotEquals(Article.builder().build(), Article.builder().build());
        assertEquals(Article.builder().build().hashCode(), Article.builder().build().hashCode());
    }
}

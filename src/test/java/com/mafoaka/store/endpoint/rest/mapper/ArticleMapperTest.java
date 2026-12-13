package com.mafoaka.store.endpoint.rest.mapper;

import static java.util.UUID.randomUUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mafoaka.store.endpoint.rest.model.article.Article;
import com.mafoaka.store.endpoint.rest.model.article.CreateArticle;
import com.mafoaka.store.endpoint.rest.model.article.UpdateArticle;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.model.article.ArticleChange;
import com.mafoaka.store.model.article.ArticleDraft;
import com.mafoaka.store.model.article.ArticleStatus;
import java.io.IOException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

class ArticleMapperTest {
    private final ArticleMapper mapper = new ArticleMapper();

    @Test void mapsACreateRequestToADraftWithTrimmedTextAndItsCover() {
        UUID authorId = randomUUID();
        ArticleDraft draft = mapper.toDomain(new CreateArticle(" Linen ", " Fashion ", " Soft. ", new MockMultipartFile("cover", "c.png", "image/png", new byte[]{1}), true), authorId);
        assertEquals(authorId, draft.authorId());
        assertEquals("Linen", draft.title());
        assertEquals("Fashion", draft.category());
        assertEquals("Soft.", draft.body());
        assertEquals("c.png", draft.cover().fileName());
        assertArrayEquals(new byte[]{1}, draft.cover().content());
        assertTrue(draft.publish());
    }

    @Test void anAbsentOrEmptyCoverIsNoCover() {
        assertNull(mapper.toDomain(new CreateArticle("a", "b", "c", null, false), randomUUID()).cover());
        assertNull(mapper.toDomain(new CreateArticle("a", "b", "c", new MockMultipartFile("cover", new byte[0]), false), randomUUID()).cover());
    }

    @Test void mapsAnUpdateRequestToAChange() {
        ArticleChange change = mapper.toDomain(new UpdateArticle(" T ", " C ", " B ", null, true, true));
        assertEquals("T", change.title());
        assertEquals("C", change.category());
        assertEquals("B", change.body());
        assertNull(change.cover());
        assertTrue(change.publish());
        assertTrue(change.removeCover());
    }

    @Test void anUnreadableCoverIsABadRequest() throws IOException {
        MultipartFile cover = mock(MultipartFile.class);
        when(cover.getBytes()).thenThrow(new IOException("disk"));
        assertThrows(BadRequestException.class, () -> mapper.toDomain(new CreateArticle("a", "b", "c", cover, false), randomUUID()));
    }

    @Test void mapsAnArticleToItsRestModelWithTheCoverRoute() {
        UUID id = randomUUID(), authorId = randomUUID();
        Instant created = Instant.parse("2026-12-13T08:30:00Z"), published = Instant.parse("2026-12-14T09:00:00Z");
        var article = com.mafoaka.store.model.article.Article.builder().id(id).authorId(authorId).title("Linen").category("Fashion").body("Soft.").coverKey("k1")
                .status(ArticleStatus.PUBLISHED).createdAt(created).publishedAt(published).updatedAt(published).build();
        Article rest = mapper.toRest(article, "Soft.", 3);
        assertEquals(new Article(id, authorId, "Linen", "Fashion", "Soft.", "Soft.", 3, "/v1/images/k1/full", "PUBLISHED", created, published, published), rest);
        assertNull(mapper.toRest(article.toBuilder().coverKey(null).build(), "", 1).coverUrl());
    }
}

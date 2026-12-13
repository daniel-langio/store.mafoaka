package com.mafoaka.store.endpoint.rest.validator;

import static org.junit.jupiter.api.Assertions.*;

import com.mafoaka.store.endpoint.rest.model.article.CreateArticle;
import com.mafoaka.store.endpoint.rest.model.article.UpdateArticle;
import com.mafoaka.store.endpoint.rest.validator.article.ArticleValidator;
import com.mafoaka.store.exception.BadRequestException;
import org.junit.jupiter.api.Test;

class ArticleValidatorTest {
    private final ArticleValidator validator = new ArticleValidator();

    private String message(Runnable validation) { return assertThrows(BadRequestException.class, validation::run).getMessage(); }

    @Test void acceptsTheLimitsThemselves() {
        assertDoesNotThrow(() -> validator.validate(new CreateArticle("t".repeat(120), "c".repeat(40), "b".repeat(50000), null, false)));
        assertDoesNotThrow(() -> validator.validate(new UpdateArticle("t", "c", "b", null, true, false)));
    }

    @Test void rejectsEachInvalidFieldWithItsLimit() {
        assertEquals("The article is required.", message(() -> validator.validate((CreateArticle) null)));
        assertEquals("The article is required.", message(() -> validator.validate((UpdateArticle) null)));
        assertEquals("Title must be 1-120 characters.", message(() -> validator.validate(new CreateArticle(null, "c", "b", null, false))));
        assertEquals("Title must be 1-120 characters.", message(() -> validator.validate(new CreateArticle(" ", "c", "b", null, false))));
        assertEquals("Title must be 1-120 characters.", message(() -> validator.validate(new CreateArticle("t".repeat(121), "c", "b", null, false))));
        assertEquals("Category must be 1-40 characters.", message(() -> validator.validate(new CreateArticle("t", "", "b", null, false))));
        assertEquals("Category must be 1-40 characters.", message(() -> validator.validate(new CreateArticle("t", "c".repeat(41), "b", null, false))));
        assertEquals("Body must be 1-50 000 characters.", message(() -> validator.validate(new CreateArticle("t", "c", null, null, false))));
        assertEquals("Body must be 1-50 000 characters.", message(() -> validator.validate(new UpdateArticle("t", "c", "b".repeat(50001), null, false, false))));
    }
}

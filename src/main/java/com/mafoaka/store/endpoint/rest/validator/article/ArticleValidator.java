package com.mafoaka.store.endpoint.rest.validator.article;

import com.mafoaka.store.endpoint.rest.model.article.CreateArticle;
import com.mafoaka.store.endpoint.rest.model.article.UpdateArticle;
import com.mafoaka.store.exception.BadRequestException;
import org.springframework.stereotype.Component;

@Component
public class ArticleValidator {
    public void validate(CreateArticle article) {
        if (article == null) throw new BadRequestException("The article is required.");
        validate(article.title(), article.category(), article.body());
    }

    public void validate(UpdateArticle article) {
        if (article == null) throw new BadRequestException("The article is required.");
        validate(article.title(), article.category(), article.body());
    }

    private void validate(String title, String category, String body) {
        if (trim(title).isEmpty() || trim(title).length() > 120) throw new BadRequestException("Title must be 1-120 characters.");
        if (trim(category).isEmpty() || trim(category).length() > 40) throw new BadRequestException("Category must be 1-40 characters.");
        if (trim(body).isEmpty() || trim(body).length() > 50000) throw new BadRequestException("Body must be 1-50 000 characters.");
    }

    private String trim(String text) { return text == null ? "" : text.trim(); }
}

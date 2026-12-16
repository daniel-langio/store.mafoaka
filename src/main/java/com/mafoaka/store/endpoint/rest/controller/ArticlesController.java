package com.mafoaka.store.endpoint.rest.controller;

import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.rest.mapper.ArticleMapper;
import com.mafoaka.store.endpoint.rest.model.article.Article;
import com.mafoaka.store.endpoint.rest.model.article.CreateArticle;
import com.mafoaka.store.endpoint.rest.model.article.UpdateArticle;
import com.mafoaka.store.endpoint.rest.validator.PageValidator;
import com.mafoaka.store.endpoint.rest.validator.article.ArticleValidator;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.article.ArticleService;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/v1/articles")
public class ArticlesController {
    private final ArticleService articles;
    private final ArticleMapper mapper;
    private final ArticleValidator validator;
    private final PageValidator pageValidator;
    private final CurrentUser currentUser;

    public ArticlesController(ArticleService articles, ArticleMapper mapper, ArticleValidator validator, PageValidator pageValidator, CurrentUser currentUser) {
        this.articles = articles; this.mapper = mapper; this.validator = validator; this.pageValidator = pageValidator; this.currentUser = currentUser;
    }

    private Article toRest(com.mafoaka.store.model.article.Article article) { return mapper.toRest(article, articles.excerpt(article), articles.readingMinutes(article)); }

    @GetMapping
    public List<Article> listArticles(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int pageSize,
                                      @RequestParam(required = false) UUID authorId, @RequestParam(required = false) String q, Principal principal) {
        pageValidator.validate(page, pageSize);
        return articles.list(authorId, q, currentUser.find(principal).orElse(null), page, pageSize).items().stream().map(this::toRest).toList();
    }

    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Article createArticle(@RequestParam(required = false) String title, @RequestParam(required = false) String category, @RequestParam(required = false) String body,
                                 @RequestParam(required = false) MultipartFile cover, @RequestParam(defaultValue = "false") boolean publish, Principal principal) {
        AppUser author = currentUser.require(principal);
        CreateArticle request = new CreateArticle(title, category, body, cover, publish);
        validator.validate(request);
        return toRest(articles.create(mapper.toDomain(request, author.id())));
    }

    @GetMapping("/{articleId}")
    public Article getArticleById(@PathVariable UUID articleId, Principal principal) {
        return toRest(articles.get(articleId, currentUser.find(principal).orElse(null)));
    }

    @PutMapping(value = "/{articleId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Article updateArticle(@PathVariable UUID articleId, @RequestParam(required = false) String title, @RequestParam(required = false) String category,
                                 @RequestParam(required = false) String body, @RequestParam(required = false) MultipartFile cover,
                                 @RequestParam(defaultValue = "false") boolean publish, @RequestParam(defaultValue = "false") boolean removeCover, Principal principal) {
        AppUser actor = currentUser.require(principal);
        UpdateArticle request = new UpdateArticle(title, category, body, cover, publish, removeCover);
        validator.validate(request);
        return toRest(articles.update(articleId, mapper.toDomain(request), actor));
    }

    @DeleteMapping("/{articleId}")
    public Article deleteArticle(@PathVariable UUID articleId, Principal principal) {
        return toRest(articles.unpublish(articleId, currentUser.require(principal)));
    }
}

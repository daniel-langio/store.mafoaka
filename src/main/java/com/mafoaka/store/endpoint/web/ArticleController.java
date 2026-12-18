package com.mafoaka.store.endpoint.web;

import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.rest.mapper.ArticleMapper;
import com.mafoaka.store.endpoint.rest.model.article.CreateArticle;
import com.mafoaka.store.endpoint.rest.model.article.UpdateArticle;
import com.mafoaka.store.endpoint.rest.validator.article.ArticleValidator;
import com.mafoaka.store.exception.ApiException;
import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.model.article.Article;
import com.mafoaka.store.model.article.ArticlePage;
import com.mafoaka.store.model.article.ArticleStatus;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.article.ArticleService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.UriComponentsBuilder;

/** The articles index, the reading page, the editor and the Articles tab of the user page. */
@Controller
class ArticleController {
    private static final int INDEX_PAGE_SIZE = 12, MORE_COUNT = 3, MAX_PAGE_SIZE = 500, DEFAULT_TAB_PAGE_SIZE = 12;
    private static final String PANEL_SWAP = "fragments :: userPanelSwap";
    private static final String ARTICLE_GRID = "fragments :: userArticles(items=${items},oob=true)";
    private final ArticleService articles;
    private final ArticleViews views;
    private final ArticleValidator validator;
    private final ArticleMapper mapper;
    private final CurrentUser currentUser;
    private final Layout layout;
    private final String baseUrl;

    ArticleController(ArticleService articles, ArticleViews views, ArticleValidator validator, ArticleMapper mapper, CurrentUser currentUser, Layout layout,
                      @Value("${app.base-url}") String baseUrl) {
        this.articles = articles; this.views = views; this.validator = validator; this.mapper = mapper; this.currentUser = currentUser; this.layout = layout; this.baseUrl = baseUrl;
    }

    @GetMapping("/articles")
    String index(@RequestParam(defaultValue = "1") int page, Model m, HttpSession s, Principal p) {
        layout.fill(m, s, p);
        ArticlePage found = articles.list(null, null, null, Math.max(page, 1), INDEX_PAGE_SIZE);
        m.addAttribute("section", "articles");
        m.addAttribute("items", views.of(found.items()));
        m.addAttribute("page", Math.max(page, 1));
        m.addAttribute("hasNext", found.hasNext());
        return "articles";
    }

    @GetMapping("/articles/{id}")
    String read(@PathVariable UUID id, Model m, HttpSession s, Principal p) {
        AppUser me = layout.fill(m, s, p);
        Article article = articles.get(id, me);
        AppUser author = views.author(article.authorId());
        ArticleView view = views.of(article, author);
        m.addAttribute("section", "articles");
        m.addAttribute("view", view);
        m.addAttribute("html", articles.render(article));
        m.addAttribute("more", views.of(articles.moreFromAuthor(article, MORE_COUNT)));
        m.addAttribute("mine", me != null && me.id().equals(article.authorId()));
        m.addAttribute("canEdit", me != null && (me.admin() || me.id().equals(article.authorId())));
        m.addAttribute("canUnpublish", me != null && article.status() != ArticleStatus.UNPUBLISHED && (me.admin() || me.id().equals(article.authorId())));
        m.addAttribute("meta", new PageMeta(view.excerpt(), article.coverKey() == null ? null : baseUrl + article.fullUrl(), baseUrl + "/articles/" + id, article.status() == ArticleStatus.PUBLISHED));
        return "article";
    }

    @GetMapping("/articles/new")
    String writeForm(Model m, HttpSession s, Principal p) {
        layout.fill(m, s, p);
        m.addAttribute("section", "articles");
        return "article-form";
    }

    @GetMapping("/articles/{id}/edit")
    String editForm(@PathVariable UUID id, Model m, HttpSession s, Principal p) {
        AppUser me = layout.fill(m, s, p);
        Article article = articles.getForChange(id, me);
        m.addAttribute("section", "articles");
        m.addAttribute("article", article);
        m.addAttribute("title", article.title());
        m.addAttribute("category", article.category());
        m.addAttribute("body", article.body());
        return "article-form";
    }

    @PostMapping("/articles")
    String create(@RequestParam(defaultValue = "") String title, @RequestParam(defaultValue = "") String category, @RequestParam(defaultValue = "") String body,
                  @RequestParam(required = false) MultipartFile cover, @RequestParam(defaultValue = "false") boolean publish, Model m, HttpSession s, Principal p,
                  HttpServletResponse response) {
        AppUser me = layout.fill(m, s, p);
        CreateArticle request = new CreateArticle(title, category, body, cover, publish);
        try {
            validator.validate(request);
            return "redirect:/articles/" + articles.create(mapper.toDomain(request, me.id())).id();
        } catch (BadRequestException | BadGatewayException e) {
            return form(e, null, title, category, body, m, response);
        }
    }

    @PostMapping("/articles/{id}")
    String update(@PathVariable UUID id, @RequestParam(defaultValue = "") String title, @RequestParam(defaultValue = "") String category, @RequestParam(defaultValue = "") String body,
                  @RequestParam(required = false) MultipartFile cover, @RequestParam(defaultValue = "false") boolean publish,
                  @RequestParam(defaultValue = "false") boolean removeCover, Model m, HttpSession s, Principal p, HttpServletResponse response) {
        AppUser me = layout.fill(m, s, p);
        UpdateArticle request = new UpdateArticle(title, category, body, cover, publish, removeCover);
        try {
            validator.validate(request);
            return "redirect:/articles/" + articles.update(id, mapper.toDomain(request), me).id();
        } catch (BadRequestException | BadGatewayException e) {
            return form(e, articles.getForChange(id, me), title, category, body, m, response);
        }
    }

    private String form(ApiException error, Article article, String title, String category, String body, Model m, HttpServletResponse response) {
        response.setStatus(error.status().value());
        m.addAttribute("error", error.getMessage());
        m.addAttribute("section", "articles");
        m.addAttribute("article", article);
        m.addAttribute("title", title.trim());
        m.addAttribute("category", category.trim());
        m.addAttribute("body", body);
        return "article-form";
    }

    @PostMapping("/articles/{id}/unpublish")
    String unpublish(@PathVariable UUID id, Principal p) {
        AppUser me = currentUser.require(p);
        Article unpublished = articles.unpublish(id, me);
        return me.id().equals(unpublished.authorId()) ? "redirect:/profile?tab=articles" : "redirect:/articles";
    }

    /** htmx: the Markdown of the editor as the reading page shows it. */
    @PostMapping("/articles/preview")
    String preview(@RequestParam(defaultValue = "") String body, Model m) {
        m.addAttribute("html", articles.render(body));
        return "fragments :: articlePreview(html=${html})";
    }

    @GetMapping(value = "/u/{handle}", params = "tab=articles")
    String userArticles(@PathVariable String handle, @RequestParam(required = false) String q, @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "" + DEFAULT_TAB_PAGE_SIZE) int pageSize, Model m, HttpSession s, Principal p) {
        AppUser me = layout.fill(m, s, p);
        AppUser author = views.author(handle);
        articlesModel(author, me, "/u/" + author.handle(), q, page, pageSize, m);
        m.addAttribute("favorites", List.of());
        return "profile";
    }

    @GetMapping(value = "/profile", params = "tab=articles")
    String profileArticles(@RequestParam(required = false) String q, @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "" + DEFAULT_TAB_PAGE_SIZE) int pageSize, Model m, HttpSession s, Principal p) {
        AppUser me = layout.fill(m, s, p);
        articlesModel(me, me, "/profile", q, page, pageSize, m);
        m.addAttribute("favorites", List.of());
        return "profile";
    }

    /** htmx: swaps only the article grid and its count while searching. */
    @GetMapping(value = "/u/{handle}", params = "tab=articles", headers = {"HX-Request", "!HX-History-Restore-Request"})
    String userArticlesGrid(@PathVariable String handle, @RequestParam(required = false) String q, @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "" + DEFAULT_TAB_PAGE_SIZE) int pageSize, Model m, Principal p) {
        AppUser author = views.author(handle);
        articlesModel(author, currentUser.find(p).orElse(null), "/u/" + author.handle(), q, page, pageSize, m);
        return ARTICLE_GRID;
    }

    @GetMapping(value = "/profile", params = "tab=articles", headers = {"HX-Request", "!HX-History-Restore-Request"})
    String profileArticlesGrid(@RequestParam(required = false) String q, @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "" + DEFAULT_TAB_PAGE_SIZE) int pageSize, Model m, Principal p) {
        AppUser me = currentUser.require(p);
        articlesModel(me, me, "/profile", q, page, pageSize, m);
        return ARTICLE_GRID;
    }

    /** Out-of-range pages and sizes are clamped to the nearest valid one. */
    /** htmx: a tab switch swaps the panel, the count and the search form. */
    @GetMapping(value = "/u/{handle}", params = "tab=articles", headers = {"HX-Request", "!HX-History-Restore-Request", "HX-Target=panel"})
    String userArticlesPanel(@PathVariable String handle, @RequestParam(required = false) String q, @RequestParam(defaultValue = "1") int page,
                             @RequestParam(defaultValue = "" + DEFAULT_TAB_PAGE_SIZE) int pageSize, Model m, Principal p) {
        AppUser author = views.author(handle);
        articlesModel(author, currentUser.find(p).orElse(null), "/u/" + author.handle(), q, page, pageSize, m);
        return PANEL_SWAP;
    }

    @GetMapping(value = "/profile", params = "tab=articles", headers = {"HX-Request", "!HX-History-Restore-Request", "HX-Target=panel"})
    String profileArticlesPanel(@RequestParam(required = false) String q, @RequestParam(defaultValue = "1") int page,
                                @RequestParam(defaultValue = "" + DEFAULT_TAB_PAGE_SIZE) int pageSize, Model m, Principal p) {
        AppUser me = currentUser.require(p);
        articlesModel(me, me, "/profile", q, page, pageSize, m);
        return PANEL_SWAP;
    }

    private void articlesModel(AppUser owner, AppUser me, String userPath, String q, int page, int pageSize, Model m) {
        String text = q == null ? "" : q.trim();
        int size = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);
        int wanted = Math.max(page, 1);
        ArticlePage found = articles.list(owner.id(), text, me, wanted, size);
        int pages = (int) Math.max(1, (found.total() + size - 1) / size);
        int current = Math.min(wanted, pages);
        if (current != wanted) found = articles.list(owner.id(), text, me, current, size);
        m.addAttribute("me", me);
        m.addAttribute("owner", owner);
        m.addAttribute("userPath", userPath);
        m.addAttribute("searchPath", userPath + "?tab=articles");
        m.addAttribute("tab", "articles");
        m.addAttribute("noun", "article");
        m.addAttribute("q", text);
        m.addAttribute("items", views.of(found.items()));
        m.addAttribute("total", found.total());
        m.addAttribute("page", current);
        m.addAttribute("pages", pages);
        m.addAttribute("prevUrl", current > 1 ? pageUrl(userPath, text, current - 1, size) : null);
        m.addAttribute("nextUrl", current < pages ? pageUrl(userPath, text, current + 1, size) : null);
        m.addAttribute("mine", me != null && me.id().equals(owner.id()));
    }

    private String pageUrl(String userPath, String text, int page, int size) {
        UriComponentsBuilder url = UriComponentsBuilder.fromPath(userPath).queryParam("tab", "articles");
        if (!text.isEmpty()) url.queryParam("q", text);
        if (size != DEFAULT_TAB_PAGE_SIZE) url.queryParam("pageSize", size);
        return url.queryParam("page", page).encode().build().toUriString();
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    String tooBig() { return "redirect:/articles/new?toolarge"; }
}

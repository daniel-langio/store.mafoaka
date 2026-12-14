package com.mafoaka.store.endpoint.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The article templates keep the checklist: one h1, the main landmark, labelled fields, alt text and the controls of the editor. */
class ArticleTemplatesTest {
    private String resource(String path) throws IOException {
        return Files.readString(Path.of("src/main/resources", path), StandardCharsets.UTF_8);
    }

    private long count(String text, String regex) { return Pattern.compile(regex).matcher(text).results().count(); }

    @Test void everyArticlePageHasOneH1AndTheMainLandmark() throws IOException {
        for (String page : new String[]{"templates/articles.html", "templates/article.html", "templates/article-form.html"}) {
            String html = resource(page);
            assertEquals(1, count(html, "<h1[ >]"), page);
            assertTrue(html.contains("<main id=\"main\""), page);
        }
    }

    @Test void aHiddenArticleStatesItsStateAndWhoSeesItInText() throws IOException {
        String page = resource("templates/article.html");
        assertTrue(page.contains("<p class=\"notice\" th:if=\"${view.article.status.name() != 'PUBLISHED'}\""));
        assertTrue(page.contains("'only you and admins' : 'only its author and admins') + ' can see this article.'"));
    }

    @Test void theCoverAndTheCardImagesHaveAnAlt() throws IOException {
        assertTrue(resource("templates/article.html").contains("th:alt=\"'Cover image of ' + ${view.article.title}\""));
        assertTrue(resource("templates/fragments.html").contains("th:src=\"${v.article.thumbUrl}\" alt=\"\""));
    }

    @Test void theEditorHasLabelledFieldsHintsAndTheTwoSubmitButtons() throws IOException {
        String form = resource("templates/article-form.html");
        for (String field : new String[]{"title", "category", "cover", "body"}) {
            assertTrue(form.contains("<label for=\"" + field + "\""), field);
            assertTrue(form.contains("aria-describedby=\"" + field + "-hint\""), field);
        }
        assertTrue(form.contains("SAVE DRAFT"));
        assertTrue(form.contains("name=\"publish\" value=\"true\""));
        assertTrue(form.contains("hx-post=\"/articles/preview\""));
        assertTrue(form.contains("data-unsaved"));
        assertTrue(form.contains("role=\"alert\""));
    }

    @Test void theNavigationLinksToTheArticlesAndMarksTheCurrentSection() throws IOException {
        assertTrue(resource("templates/layout.html").contains("th:attr=\"aria-current=${section == 'articles'} ? 'page' : null\">ARTICLES</a>"));
    }

    @Test void theUserPageHasTheTabsAndSearchesTheActiveTabOnly() throws IOException {
        String profile = resource("templates/profile.html"), layout = resource("templates/layout.html");
        assertTrue(profile.contains("<nav class=\"tabs\" aria-label=\"Sections\">"));
        assertTrue(profile.contains("th:attr=\"aria-current=${tab == 'articles'} ? 'page' : null,hx-get=${articlesUrl}\""));
        assertTrue(layout.contains("<input type=\"hidden\" name=\"tab\" value=\"articles\" th:if=\"${tab == 'articles'}\">"));
        assertTrue(layout.contains("hx-get=${searchPath ?: userPath}"));
    }

    @Test void theArticlesGridHasAnAccessiblePagerThatHtmxSwapsInPlace() throws IOException {
        String fragments = resource("templates/fragments.html");
        assertTrue(fragments.contains("class=\"pager\" aria-label=\"Pagination\""));
        assertTrue(fragments.contains("rel=\"prev\""));
        assertTrue(fragments.contains("rel=\"next\""));
        assertTrue(fragments.contains("aria-current=\"page\" th:text=\"'Page ' + ${page} + ' of ' + ${pages}\""));
        assertTrue(fragments.contains("th:attr=\"hx-get=${nextUrl}\" hx-target=\"#grid\" hx-push-url=\"true\""));
        assertTrue(resource("templates/fragments.html").contains("data-total="));
    }

    @Test void theTabsSwapOnlyThePanelWithHtmxAndStayPlainLinksWithoutIt() throws IOException {
        String profile = resource("templates/profile.html");
        assertEquals(2, count(profile, "hx-target=\"#panel\" hx-swap=\"innerHTML\" hx-push-url=\"true\" hx-indicator=\"#panel\" hx-sync=\"#search:replace\""));
        assertTrue(profile.contains("<a data-tab=\"products\" th:href=\"${userPath}\""));
        assertTrue(profile.contains("<a data-tab=\"articles\" th:href=\"${articlesUrl}\""));
        assertTrue(profile.contains("<div id=\"panel\" th:insert=\"~{fragments :: userPanel}\"></div>"));
        String fragments = resource("templates/fragments.html");
        assertTrue(fragments.contains("th:fragment=\"userPanelSwap\""));
        assertTrue(fragments.contains("~{layout :: userSearch(true)}"));
        assertTrue(fragments.contains("~{fragments :: resultCount(true)}"));
        assertTrue(resource("templates/layout.html").contains("<form id=\"search\" th:fragment=\"userSearch(oob)\""));
    }

    @Test void theScriptMovesTheTabMarkerAfterEachSwapOfThePanel() throws IOException {
        String script = resource("static/site.js");
        assertTrue(script.contains("e.target.id !== \"panel\""));
        assertTrue(script.contains("a.setAttribute(\"aria-current\", \"page\")"));
        assertTrue(script.contains("document.addEventListener(\"input\", e => { if (e.target.id === \"q\") filterCards(); });"));
    }

    @Test void theArticleHeadCarriesTheDescriptionAndTheOpenGraphTags() throws IOException {
        String layout = resource("templates/layout.html");
        for (String tag : new String[]{"og:title", "og:description", "og:image", "og:url"}) assertTrue(layout.contains("property=\"" + tag + "\""), tag);
        assertTrue(layout.contains("th:content=\"${meta != null} ? ${meta.description}"));
    }
}

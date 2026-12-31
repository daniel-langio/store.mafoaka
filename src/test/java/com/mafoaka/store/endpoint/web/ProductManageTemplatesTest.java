package com.mafoaka.store.endpoint.web;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ProductManageTemplatesTest {
    private String resource(String path) throws IOException { return Files.readString(Path.of("src/main/resources", path), StandardCharsets.UTF_8); }

    @Test void aManagedCardUnlistsOrRelistsInOneClickAndKeepsDeleteInAMenuThatAsksFirst() throws IOException {
        String fragments = resource("templates/fragments.html");
        assertTrue(fragments.contains("th:text=\"${p.archived} ? 'RESTORE' : (${p.listed} ? 'UNLIST' : 'RELIST')\""));
        assertTrue(fragments.contains("<details class=\"menu\">"));
        int menu = fragments.indexOf("<details class=\"menu\">"), delete = fragments.indexOf("<button class=\"btn danger\">DELETE</button>");
        assertTrue(delete > menu && delete < fragments.indexOf("</details>", menu));
        assertTrue(fragments.contains("th:attr=\"data-confirm='Delete ' + ${p.name} + '? This cannot be undone.'\""));
        assertFalse(fragments.contains("showDelete"));
    }

    @Test void anUnlistedCardStatesItInTextAndCannotBeBought() throws IOException {
        String fragments = resource("templates/fragments.html");
        assertTrue(fragments.contains("<p th:if=\"${!p.listed and !p.archived}\"><span class=\"badge\">UNLISTED</span></p>"));
        assertTrue(fragments.contains("th:text=\"'ARCHIVED, deleted on ' + ${p.archivedDate.plusDays(archiveDays)}\""));
        assertTrue(fragments.contains("<button class=\"btn\" th:if=\"${p.listed}\" th:attr=\"hx-post=@{/cart/add/{id}(id=${p.id})}"));
        assertTrue(resource("templates/product.html").contains("<p class=\"notice\" th:unless=\"${product.listed}\">Unlisted: only you and admins can see this product.</p>"));
    }

    @Test void theCardMenuArchivesBeforeItDeletes() throws IOException {
        String fragments = resource("templates/fragments.html");
        int menu = fragments.indexOf("<details class=\"menu\">\n        <summary class=\"btn\">");
        assertTrue(menu > 0);
        int archive = fragments.indexOf("<button class=\"btn\">ARCHIVE</button>", menu), delete = fragments.indexOf("<button class=\"btn danger\">DELETE</button>", menu);
        assertTrue(archive > 0 && archive < delete);
    }

    @Test void theSelectToolbarCountsAndOffersTheThreeActionsForTheCheckedProducts() throws IOException {
        String fragments = resource("templates/fragments.html");
        assertTrue(fragments.contains("data-select-toggle aria-pressed=\"false\" aria-controls=\"bulk\">SELECT</button>"));
        assertTrue(fragments.contains("role=\"status\" aria-live=\"polite\" aria-atomic=\"true\"><span data-selected-count>0</span> selected</p>"));
        assertTrue(fragments.contains("data-select-all>SELECT ALL</button>"));
        for (String action : new String[]{"unlist", "relist", "archive", "restore", "delete"}) assertTrue(fragments.contains("name=\"action\" value=\"" + action + "\""), action);
        assertTrue(fragments.contains("hx-include=\"#q\""));
        assertTrue(fragments.contains("<label class=\"pick\" th:if=\"${manage}\"><input type=\"checkbox\" name=\"ids\" th:value=\"${p.id}\" form=\"bulk\"> <span>Select<span class=\"sr-only\""));
        assertTrue(fragments.contains("th:with=\"manage=false\""));
    }

    @Test void theScriptKeepsSelectModeAcrossSwapsConfirmsTheCountAndClosesMenusWithEscape() throws IOException {
        String script = resource("static/site.js");
        assertTrue(script.contains("htmx:beforeSwap"));
        assertTrue(script.contains("b.checked = keptSelection.has(b.value)"));
        assertTrue(script.contains("\"Delete \" + count + (count === 1 ? \" product\" : \" products\") + \"? This cannot be undone.\""));
        assertTrue(script.contains("e.key === \"Escape\" && open"));
        assertTrue(script.contains("setSelectMode(false);"));
        assertTrue(script.contains("document.documentElement.classList.add(\"js\")"));
    }

    @Test void theProductPageLinksItsSourceInANewTabOnlyWhenItHasOneAndTheSellFormOffersIt() throws IOException {
        assertTrue(resource("templates/product.html").contains("<li th:if=\"${product.sourceUrl != null}\"><a th:href=\"${product.sourceUrl}\" rel=\"nofollow noopener noreferrer\" target=\"_blank\">Source<span class=\"sr-only\"> (opens in a new tab)</span></a></li>"));
        String sell = resource("templates/sell.html");
        assertTrue(sell.contains("<label for=\"sourceUrl\">Source (optional)</label><input id=\"sourceUrl\" name=\"sourceUrl\" type=\"url\""));
        assertTrue(sell.contains("aria-describedby=\"sourceUrl-hint\""));
    }

    @Test void anImageLinkFallsBackToTheColorWhenItFailsAndTheEditorIsReachable() throws IOException {
        String fragments = resource("templates/fragments.html"), product = resource("templates/product.html"), edit = resource("templates/product-edit.html");
        assertTrue(fragments.contains("<img th:if=\"${p.thumbUrl != null}\" th:src=\"${p.thumbUrl}\" alt=\"\" loading=\"lazy\" referrerpolicy=\"no-referrer\" onerror=\"this.hidden=true\">"));
        assertTrue(product.contains("<div class=\"pimg stage\" th:style=\"'background:' + ${product.color}\">"));
        assertTrue(product.contains("th:alt=\"${product.name}\" referrerpolicy=\"no-referrer\" onerror=\"this.hidden=true\""));
        assertTrue(product.contains("<p th:if=\"${canEdit}\"><a class=\"btn inline\" th:href=\"@{/products/{id}/edit(id=${product.id})}\">EDIT</a></p>"));
        assertTrue(fragments.contains("<a class=\"btn\" th:href=\"@{/products/{id}/edit(id=${p.id})}\">EDIT</a>"));
        assertTrue(edit.contains("~{fragments :: mediaField(${images}, ${video})}") && edit.contains("~{fragments :: mediaFallback}"));
        assertTrue(edit.contains("referrerpolicy=\"no-referrer\" onerror=\"this.hidden=true\""));
        assertTrue(edit.contains("MAKE COVER") && edit.contains("REMOVE"));
        assertTrue(fragments.contains("<label for=\"photoLinks\">Image links (optional)</label>"));
        assertTrue(resource("templates/sell.html").contains("~{fragments :: mediaFallback}"));
    }
}

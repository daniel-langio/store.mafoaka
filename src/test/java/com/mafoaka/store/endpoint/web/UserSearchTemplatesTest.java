package com.mafoaka.store.endpoint.web;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class UserSearchTemplatesTest {
    private String resource(String path) throws IOException {
        return Files.readString(Path.of("src/main/resources", path), StandardCharsets.UTF_8);
    }

    @Test void theSearchFormIsInterceptedByHtmxSoNothingReloadsThePage() throws IOException {
        String layout = resource("templates/layout.html");
        for (String attribute : new String[]{"hx-trigger=\"submit\"", "hx-target=\"#grid\"", "hx-push-url=\"true\"", "hx-sync=\"this:replace\"", "hx-indicator=\"#grid\"",
                "hx-trigger=\"input changed delay:300ms, search\""})
            assertTrue(layout.contains(attribute), attribute);
    }

    @Test void everyCardCarriesItsLowercaseSearchText() throws IOException {
        assertTrue(resource("templates/fragments.html").contains("data-search=${#strings.toLowerCase(p.name + '|' + (p.category ?: ''))}"));
    }

    @Test void clearSearchGoesThroughHtmxAndTheCountIsAPoliteLiveRegion() throws IOException {
        assertTrue(resource("templates/fragments.html").contains("hx-target=\"#grid\" hx-push-url=\"true\" data-clear"));
        assertTrue(resource("templates/profile.html").contains("role=\"status\" aria-live=\"polite\""));
    }

    @Test void theScriptFiltersTheCardsAtOnce() throws IOException {
        String script = resource("static/site.js");
        assertTrue(script.contains("c.hidden = !c.dataset.search.includes(term)"));
        assertTrue(script.contains("\"No \" + noun() + ' matches"'));
    }
}

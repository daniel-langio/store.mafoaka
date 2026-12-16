package com.mafoaka.store.endpoint.web;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class RequestFailureScriptTest {
    @Test void aFailedHtmxRequestShowsAnAlertWithTheFix() throws Exception {
        String script = Files.readString(Path.of("src/main/resources/static/site.js"));
        assertTrue(script.contains("\"Your session expired. Reload the page.\""));
        assertTrue(script.contains("\"You cannot do that, or your session expired. Reload the page.\""));
        assertTrue(script.contains("\"Something went wrong. Try again.\""));
        assertTrue(script.contains("message.setAttribute(\"role\", \"alert\")"));
        assertTrue(script.contains("addEventListener(\"htmx:responseError\", e => showRequestError(e.detail.xhr.status))"));
        assertTrue(script.contains("addEventListener(\"htmx:sendError\""));
    }
}

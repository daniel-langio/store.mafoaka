package com.mafoaka.store.endpoint.web;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class LoginTemplatesTest {
    private String resource(String path) throws IOException { return Files.readString(Path.of("src/main/resources", path), StandardCharsets.UTF_8); }

    @Test void theLoginLinksCarryTheCurrentPage() throws IOException {
        String layout = resource("templates/layout.html");
        assertTrue(layout.contains("th:href=\"@{/login(next=${currentPath})}\""));
        assertTrue(layout.contains("th:href=\"@{/register(next=${currentPath})}\""));
    }

    @Test void theFormsPostTheNextPageAndTheLinksBetweenThemKeepIt() throws IOException {
        String login = resource("templates/login.html"), register = resource("templates/register.html");
        assertTrue(login.contains("<input type=\"hidden\" name=\"next\" th:if=\"${param.next != null}\" th:value=\"${param.next[0]}\">"));
        assertTrue(login.contains("@{/register(next="));
        assertTrue(register.contains("<input type=\"hidden\" name=\"next\" th:if=\"${next != null}\" th:value=\"${next}\">"));
        assertTrue(register.contains("@{/login(next=${next})}"));
    }

    @Test void theLoginFormOffersAPreCheckedLabelledRememberMeWithItsHint() throws IOException {
        String login = resource("templates/login.html");
        assertTrue(login.contains("<label class=\"row\" for=\"remember-me\"><input id=\"remember-me\" name=\"remember-me\" type=\"checkbox\" checked aria-describedby=\"remember-me-hint\"> Keep me signed in</label>"));
        assertTrue(login.contains("<small class=\"hint\" id=\"remember-me-hint\">"));
    }
}

package com.mafoaka.store.service.article;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MarkdownRendererTest {
    private final MarkdownRenderer renderer = new MarkdownRenderer();

    @Test void rendersHeadingsEmphasisAndLists() {
        String html = renderer.toHtml("## Care\n\nWash *gently*.\n\n- cold\n- slow");
        assertTrue(html.contains("<h2>Care</h2>"));
        assertTrue(html.contains("<em>gently</em>"));
        assertTrue(html.contains("<li>cold</li>"));
    }

    @Test void rawHtmlAndScriptsAreEscapedNotRun() {
        String html = renderer.toHtml("<script>alert(1)</script>\n\n<img src=x onerror=alert(1)>\n\nText <b onclick=\"x()\">bold</b>");
        assertFalse(html.contains("<script"));
        assertFalse(html.contains("<img"));
        assertFalse(html.contains("<b "));
        assertTrue(html.contains("&lt;script&gt;"));
    }

    @Test void dangerousLinkAndImageUrlsAreDropped() {
        String html = renderer.toHtml("[click](javascript:alert(1)) [data](data:text/html;base64,PHNjcmlwdD4=) ![x](javascript:alert(2)) [vb](vbscript:x)");
        assertFalse(html.toLowerCase().contains("javascript:"));
        assertFalse(html.toLowerCase().contains("vbscript:"));
        assertFalse(html.toLowerCase().contains("data:text"));
    }

    @Test void safeLinksStayAndAskSearchEnginesToIgnoreThem() {
        String html = renderer.toHtml("[store](https://store.mafoaka.site/a?b=1&c=2) and [mail](mailto:hery@example.com)");
        assertTrue(html.contains("href=\"https://store.mafoaka.site/a?b=1&amp;c=2\""), html);
        assertTrue(html.contains("rel=\"nofollow ugc\""), html);
        assertTrue(html.contains("href=\"mailto:hery@example.com\""));
    }

    @Test void aNullBodyIsEmpty() {
        assertEquals("", renderer.toHtml(null));
        assertEquals("", renderer.toText(null));
    }

    @Test void theTextHasNoMarkdownMarksAndOneSpaceBetweenWords() {
        assertEquals("Care Wash gently.", renderer.toText("## Care\n\nWash   *gently*."));
        assertEquals("a b c d e f", renderer.toText("- a\n- b\n\n```\nc\n```\n\n    d\n\ne\n\n<div>raw</div>\n\nf"));
        assertEquals("x y z w", renderer.toText("x  \ny `z`\nw"));
        assertEquals("a link", renderer.toText("a [link](https://x.io)"));
    }
}

package com.mafoaka.store.service.article;

import java.util.List;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Code;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Heading;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Link;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.Paragraph;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.DefaultUrlSanitizer;
import org.commonmark.renderer.html.HtmlRenderer;
import org.springframework.stereotype.Component;

/** Markdown of the articles: raw HTML is escaped and only http, https and mailto links are kept, so an author cannot inject a script. */
@Component
public class MarkdownRenderer {
    private final Parser parser = Parser.builder().build();
    private final HtmlRenderer html = HtmlRenderer.builder().escapeHtml(true).sanitizeUrls(true).urlSanitizer(new DefaultUrlSanitizer(List.of("http", "https", "mailto")))
            .attributeProviderFactory(context -> (node, tagName, attributes) -> { if (node instanceof Link) attributes.put("rel", "nofollow ugc"); }).build();

    public String toHtml(String markdown) { return html.render(parse(markdown)); }

    /** The words of the text without Markdown marks, separated by single spaces. */
    public String toText(String markdown) {
        StringBuilder text = new StringBuilder();
        parse(markdown).accept(new AbstractVisitor() {
            @Override public void visit(Text node) { text.append(node.getLiteral()); }
            @Override public void visit(Code node) { text.append(node.getLiteral()); }
            @Override public void visit(SoftLineBreak node) { text.append(' '); }
            @Override public void visit(HardLineBreak node) { text.append(' '); }
            @Override public void visit(FencedCodeBlock node) { text.append(node.getLiteral()).append(' '); }
            @Override public void visit(IndentedCodeBlock node) { text.append(node.getLiteral()).append(' '); }
            @Override public void visit(Paragraph node) { visitChildren(node); text.append(' '); }
            @Override public void visit(Heading node) { visitChildren(node); text.append(' '); }
            @Override public void visit(ListItem node) { visitChildren(node); text.append(' '); }
        });
        return text.toString().replaceAll("\\s+", " ").trim();
    }

    private Node parse(String markdown) { return parser.parse(markdown == null ? "" : markdown); }
}

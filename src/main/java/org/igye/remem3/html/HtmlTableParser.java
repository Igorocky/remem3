package org.igye.remem3.html;

import org.apache.commons.lang3.StringUtils;
import org.igye.remem3.utils.Exn;
import org.jsoup.nodes.Attribute;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.parser.ParseError;
import org.jsoup.parser.Parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Parses untrusted HTML which may contain only tables and plain text.
 * The source HTML is never passed to the output. The result is built from scratch out of the allowed elements,
 * so all texts and attribute values are escaped. Anything which is not explicitly allowed causes an exception.
 */
public class HtmlTableParser extends HtmlBuilder {
    public static final String TABLE_CLASS = "html-output-table";

    private static final String ROOT = "";
    private static final Map<String, Set<String>> ALLOWED_CHILDREN = Map.of(
        ROOT, Set.of("table"),
        "table", Set.of("caption", "thead", "tbody", "tfoot"),
        "thead", Set.of("tr"),
        "tbody", Set.of("tr"),
        "tfoot", Set.of("tr"),
        "tr", Set.of("th", "td"),
        "caption", Set.of(),
        "th", Set.of(),
        "td", Set.of()
    );
    private static final Set<String> CELL_TAGS = Set.of("th", "td");
    private static final Set<String> CELL_ATTRS = Set.of("colspan", "rowspan");
    private static final Pattern SPAN_PATTERN = Pattern.compile("[1-9]\\d{0,2}");

    public HtmlElem parse(String html) {
        Parser parser = Parser.htmlParser().setTrackErrors(1);
        List<Node> nodes = parser.parseFragmentInput(html, Document.createShell("").body(), "");
        if (!parser.getErrors().isEmpty()) {
            ParseError error = parser.getErrors().getFirst();
            throw new Exn("Invalid HTML at position %s: %s".formatted(
                error.getCursorPos(), error.getErrorMessage()
            ));
        }
        return frag(convertChildren(ROOT, nodes));
    }

    private List<HtmlElem> convertChildren(String parentTag, List<Node> nodes) {
        List<HtmlElem> res = new ArrayList<>();
        for (Node node : nodes) {
            switch (node) {
                case TextNode textNode -> {
                    String text = textNode.getWholeText();
                    if (StringUtils.isNotBlank(text)) {
                        res.add(ROOT.equals(parentTag) ? pre(text(StringUtils.strip(text, "\r\n"))) : text(text));
                    }
                }
                case Element element -> res.add(convertElement(parentTag, element));
                default -> throw new Exn("Unsupported HTML content: %s.".formatted(node.nodeName()));
            }
        }
        return res;
    }

    private HtmlElem convertElement(String parentTag, Element element) {
        String tag = element.normalName();
        if (!ALLOWED_CHILDREN.containsKey(tag)) {
            throw new Exn("Unsupported HTML element <%s>.".formatted(tag));
        }
        if (!ALLOWED_CHILDREN.get(parentTag).contains(tag)) {
            throw new Exn("HTML element <%s> is not allowed inside %s.".formatted(
                tag, ROOT.equals(parentTag) ? "the text" : "<%s>".formatted(parentTag)
            ));
        }
        List<HtmlElem> children = convertChildren(tag, element.childNodes());
        //the empty text makes HtmlTag always render the closing tag
        HtmlTag res = h(tag, children.isEmpty() ? List.of(text("")) : children);
        for (Attribute attr : element.attributes()) {
            validateAttr(tag, attr);
            res.attr(attr.getKey(), attr.getValue());
        }
        return "table".equals(tag) ? res.attr("class", TABLE_CLASS) : res;
    }

    private void validateAttr(String tag, Attribute attr) {
        if (!CELL_TAGS.contains(tag) || !CELL_ATTRS.contains(attr.getKey())) {
            throw new Exn("Unsupported attribute '%s' of HTML element <%s>.".formatted(attr.getKey(), tag));
        }
        if (!SPAN_PATTERN.matcher(attr.getValue()).matches()) {
            throw new Exn("Attribute '%s' of HTML element <%s> must be a number from 1 to 999.".formatted(
                attr.getKey(), tag
            ));
        }
    }
}

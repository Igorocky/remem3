package org.igye.remem3.html;

import org.igye.remem3.utils.Exn;
import org.jsoup.nodes.Attribute;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.parser.ParseError;
import org.jsoup.parser.Parser;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public class HtmlParser extends HtmlBuilder {
    private static final Set<String> ALLOWED_TAGS = Set.of(
        "table", "caption", "thead", "tbody", "tfoot", "tr", "th", "td", "br", "b", "i", "code",
        "ul", "ol", "li", "span", "div", "hr", "pre", "p"
    );
    private static final Set<String> VOID_TAGS = Set.of("br", "hr");
    private static final Predicate<String> SPAN_VALIDATOR = Pattern.compile("[1-9]\\d{0,2}").asMatchPredicate();
    private static final Predicate<String> START_VALIDATOR = Pattern.compile("-?\\d{1,9}").asMatchPredicate();
    private static final Predicate<String> CLASS_VALIDATOR = Pattern.compile("[\\w\\s-]*").asMatchPredicate();
    private static final Map<String, Predicate<String>> ALLOWED_ATTRS = Map.of(
        "colspan", SPAN_VALIDATOR,
        "rowspan", SPAN_VALIDATOR,
        "start", START_VALIDATOR,
        "class", CLASS_VALIDATOR
    );

    public HtmlElem parse(String html) {
        Parser parser = Parser.htmlParser().setTrackErrors(1);
        List<Node> nodes = parser.parseFragmentInput(html, Document.createShell("").body(), "");
        if (!parser.getErrors().isEmpty()) {
            ParseError error = parser.getErrors().getFirst();
            throw new Exn("Invalid HTML at position %s: %s".formatted(
                error.getCursorPos(), error.getErrorMessage()
            ));
        }
        return convertNodes(nodes);
    }

    /**
     * Concatenates the converted nodes without separators, because HtmlTag and HtmlFragment put a line break between
     * their children, and that would add whitespaces which are absent in the source, e.g. in "a<b>b</b>c".
     * The raw text is safe here because it consists of already escaped elements only.
     */
    private HtmlRawText convertNodes(List<Node> nodes) {
        StringBuilder sb = new StringBuilder();
        for (Node node : nodes) {
            sb.append(convertNode(node));
        }
        return rawText(sb.toString());
    }

    private HtmlElem convertNode(Node node) {
        return switch (node) {
            case TextNode textNode -> text(textNode.getWholeText());
            case Element element -> convertElement(element);
            default -> throw new Exn("Unsupported HTML content: %s.".formatted(node.nodeName()));
        };
    }

    private HtmlElem convertElement(Element element) {
        String tag = element.normalName();
        if (!ALLOWED_TAGS.contains(tag)) {
            throw new Exn("Unsupported HTML element <%s>.".formatted(tag));
        }
        //void tags must not have the closing tag, all other tags must always have it
        HtmlTag res = VOID_TAGS.contains(tag) ? h(tag) : h(tag, convertChildren(element));
        for (Attribute attr : element.attributes()) {
            validateAttr(attr);
            res.attr(attr.getKey(), attr.getValue());
        }
        return res;
    }

    private HtmlRawText convertChildren(Element element) {
        HtmlRawText children = convertNodes(element.childNodes());
        //HTML parsers skip the first line break in <pre>, so one more is needed to keep a leading empty line
        return "pre".equals(element.normalName()) && children.toString().startsWith("\n")
            ? rawText("\n" + children)
            : children;
    }

    private void validateAttr(Attribute attr) {
        Predicate<String> validator = ALLOWED_ATTRS.get(attr.getKey());
        if (validator == null) {
            throw new Exn("Unsupported HTML attribute '%s'.".formatted(attr.getKey()));
        }
        if (!validator.test(attr.getValue())) {
            throw new Exn("Invalid value '%s' of HTML attribute '%s'.".formatted(attr.getValue(), attr.getKey()));
        }
    }
}

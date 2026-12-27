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
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Parses untrusted HTML which may contain only tables and plain text.
 * The source HTML is never passed to the output. The result is built from scratch out of the allowed elements,
 * so all texts and attribute values are escaped. Anything which is not explicitly allowed causes an exception.
 */
public class HtmlParser extends HtmlBuilder {
    public static final String TABLE_CLASS = "html-output-table";

    private static final Set<String> ALLOWED_TAGS = Set.of(
        "table", "caption", "thead", "tbody", "tfoot", "tr", "th", "td"
    );
    private static final Predicate<String> SPAN_VALIDATOR = Pattern.compile("[1-9]\\d{0,2}").asMatchPredicate();
    private static final Map<String, Predicate<String>> ALLOWED_ATTRS = Map.of(
        "colspan", SPAN_VALIDATOR,
        "rowspan", SPAN_VALIDATOR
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
        return frag(convertNodes(nodes, true));
    }

    private List<HtmlElem> convertNodes(List<Node> nodes, boolean isRoot) {
        List<HtmlElem> res = new ArrayList<>();
        for (Node node : nodes) {
            switch (node) {
                case TextNode textNode -> {
                    String text = textNode.getWholeText();
                    if (StringUtils.isNotBlank(text)) {
                        res.add(isRoot ? pre(text(StringUtils.strip(text, "\r\n"))) : text(text));
                    }
                }
                case Element element -> res.add(convertElement(element));
                default -> throw new Exn("Unsupported HTML content: %s.".formatted(node.nodeName()));
            }
        }
        return res;
    }

    private HtmlElem convertElement(Element element) {
        String tag = element.normalName();
        if (!ALLOWED_TAGS.contains(tag)) {
            throw new Exn("Unsupported HTML element <%s>.".formatted(tag));
        }
        List<HtmlElem> children = convertNodes(element.childNodes(), false);
        //the empty text makes HtmlTag always render the closing tag
        HtmlTag res = h(tag, children.isEmpty() ? List.of(text("")) : children);
        for (Attribute attr : element.attributes()) {
            validateAttr(attr);
            res.attr(attr.getKey(), attr.getValue());
        }
        return "table".equals(tag) ? res.attr("class", TABLE_CLASS) : res;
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

package org.igye.remem3.app;

import org.igye.remem3.app.dto.OutputFormat;
import org.igye.remem3.html.HtmlBuilder;
import org.igye.remem3.html.HtmlElem;
import org.igye.remem3.html.HtmlParser;
import org.igye.remem3.utils.Exn;

import java.util.List;
import java.util.Map;

public class FormattedTextRenderer extends HtmlBuilder {
    /**
     * The class of the element which contains the HTML of a card. It has no predefined styles.
     * It lets the custom CSS file, which is applied to the application pages too, address the content of cards only.
     */
    public static final String CARD_HTML_CLASS = "card-html";

    private final HtmlParser htmlParser = new HtmlParser();

    /**
     * If the text cannot be rendered in the requested format, then an error and the escaped source text are rendered.
     */
    public HtmlElem render(String text, OutputFormat format) {
        return switch (format) {
            case PLAIN_TEXT -> pre(text(text));
            case HTML -> {
                try {
                    yield isolateStyles(htmlParser.parse(text));
                } catch (Exn ex) {
                    yield frag(rndErrors(List.of(ex.getMessage())), pre(text(text)));
                }
            }
        };
    }

    /**
     * Puts the content to a shadow DOM, where styles of the page are not applied, except for the inherited ones,
     * which are reset by "all: initial".
     */
    private HtmlElem isolateStyles(HtmlElem content) {
        return div("all: initial; display: block;",
            h("template", Map.of("shadowrootmode", "open"),
                h("link", Map.of("rel", "stylesheet", "href", CUSTOM_CSS_PATH)),
                h("div", Map.of("class", CARD_HTML_CLASS), content)
            )
        );
    }
}

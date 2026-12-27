package org.igye.remem3.app;

import org.igye.remem3.app.dto.OutputFormat;
import org.igye.remem3.html.HtmlBuilder;
import org.igye.remem3.html.HtmlElem;
import org.igye.remem3.html.HtmlTableParser;
import org.igye.remem3.utils.Exn;

import java.util.List;

public class FormattedTextRenderer extends HtmlBuilder {
    private final HtmlTableParser htmlTableParser = new HtmlTableParser();

    /**
     * If the text cannot be rendered in the requested format, then an error and the escaped source text are rendered.
     */
    public HtmlElem render(String text, OutputFormat format) {
        return switch (format) {
            case PLAIN_TEXT -> pre(text(text));
            case HTML -> {
                try {
                    yield htmlTableParser.parse(text);
                } catch (Exn ex) {
                    yield frag(rndErrors(List.of(ex.getMessage())), pre(text(text)));
                }
            }
        };
    }
}

package org.igye.remem3.app;

import org.igye.remem3.app.dto.OutputFormat;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class FormattedTextRendererTest {
    private final FormattedTextRenderer renderer = new FormattedTextRenderer();

    @Test
    void render_html_in_shadow_dom() {
        String html = renderer.render("a<b>b</b>", OutputFormat.HTML).toString();

        Assertions.assertTrue(html.startsWith("<div style=\"all: initial; display: block;\"><template"), html);
        Assertions.assertTrue(html.contains("<template shadowrootmode=\"open\">"), html);
        Assertions.assertTrue(html.contains("href=\"/custom.css\""), html);
        Assertions.assertTrue(html.contains("<div class=\"card-html\">a<b>b</b></div>"), html);
    }

    @Test
    void render_does_not_use_shadow_dom_for_plain_text_and_errors() {
        Assertions.assertEquals("<pre>a&lt;b</pre>", renderer.render("a<b", OutputFormat.PLAIN_TEXT).toString());

        String error = renderer.render("<script>", OutputFormat.HTML).toString();
        Assertions.assertFalse(error.contains("<template"), error);
        Assertions.assertTrue(error.contains("<pre>&lt;script&gt;</pre>"), error);
    }
}

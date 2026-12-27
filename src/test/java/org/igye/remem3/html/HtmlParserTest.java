package org.igye.remem3.html;

import org.igye.remem3.utils.Exn;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

class HtmlParserTest {
    private final HtmlParser parser = new HtmlParser();

    @Test
    void parse_table() {
        assertParsed(
            """
                <table class="html-output-table">
                  <caption>Cap</caption>
                  <thead><tr><th colspan="2">H</th></tr></thead>
                  <tbody><tr><td>A</td><td></td></tr></tbody>
                </table>
                """,
            """
                <TABLE>
                  <caption>Cap</caption>
                  <thead><tr><th colspan=2>H</th></tr></thead>
                  <tbody><tr><td>A</td><td></td></tr></tbody>
                </TABLE>
                """
        );
    }

    @Test
    void parse_adds_missing_tbody() {
        assertParsed(
            "<table class=\"html-output-table\"><tbody><tr><td>A</td></tr></tbody></table>",
            "<table><tr><td>A</td></tr></table>"
        );
    }

    @Test
    void parse_nested_table() {
        assertParsed(
            "<table class=\"html-output-table\"><tbody><tr><td>"
                + "<table class=\"html-output-table\"><tbody><tr><td>A</td></tr></tbody></table>"
                + "</td></tr></tbody></table>",
            "<table><tr><td><table><tr><td>A</td></tr></table></td></tr></table>"
        );
    }

    @Test
    void parse_deeply_nested_tables_does_not_overflow_stack() {
        int depth = 20_000;
        String html = "<table><tr><td>".repeat(depth) + "A" + "</td></tr></table>".repeat(depth);
        try {
            parser.parse(html).toString();
        } catch (Exn _) {
            //a rejection is fine too
        }
    }

    @Test
    void parse_text_around_table() {
        assertParsed(
            "Before\n  1\n<table class=\"html-output-table\"><tbody><tr><td>A</td></tr></tbody></table>\nAfter",
            "Before\n  1\n<table><tr><td>A</td></tr></table>\nAfter"
        );
    }

    @Test
    void parse_text_formatting_inside_cell() {
        assertParsed(
            "<table class=\"html-output-table\"><tbody><tr>"
                + "<td>a<b>b</b>c <i>d</i> <code>x &lt; y</code><br/>e<br/>f <b><i>g</i></b></td>"
                + "</tr></tbody></table>",
            "<table><tr>"
                + "<td>a<b>b</b>c <i>d</i> <code>x &lt; y</code><br>e<br/>f <b><i>g</i></b></td>"
                + "</tr></table>"
        );
    }

    @Test
    void parse_text_formatting_outside_table() {
        assertParsed(
            "a<b>b</b>c <i>d</i> <code>e</code><br/>f",
            "a<b>b</b>c <i>d</i> <code>e</code><br>f"
        );
    }

    @Test
    void parse_escapes_text() {
        assertParsed(
            "<table class=\"html-output-table\"><tbody><tr>"
                + "<td>&lt;script&gt;alert(1)&lt;/script&gt; &amp; &quot;</td></tr></tbody></table>",
            "<table><tr><td>&lt;script&gt;alert(1)&lt;/script&gt; &amp; \"</td></tr></table>"
        );
        assertParsed("&lt;img src=x onerror=alert(1)&gt;", "&lt;img src=x onerror=alert(1)&gt;");
    }

    @Test
    void parse_fails_on_everything_unsupported() {
        List.of(
            "<script>alert(1)</script>",
            "<table><script>alert(1)</script></table>",
            "<table><tr><td><script>alert(1)</script></td></tr></table>",
            "<table><tr><td><img src=x onerror=alert(1)></td></tr></table>",
            "<table><tr><td><a href='javascript:alert(1)'>A</a></td></tr></table>",
            "<b onclick='alert(1)'>A</b>",
            "<i style='color:red'>A</i>",
            "<code class='c'>A</code>",
            "<br onclick='alert(1)'>",
            "<b><script>alert(1)</script></b>",
            "<code><img src=x onerror=alert(1)></code>",
            "<strong>A</strong>",
            "<table><tr><td><svg onload=alert(1)></svg></td></tr></table>",
            "<table><colgroup><col></colgroup><tr><td>A</td></tr></table>",
            "<table onclick='alert(1)'><tr><td>A</td></tr></table>",
            "<table class='c'><tr><td>A</td></tr></table>",
            "<table><tr><td style='color:red'>A</td></tr></table>",
            "<table><tr><td colspan='x'>A</td></tr></table>",
            "<table><tr><td colspan='0'>A</td></tr></table>",
            "<style>td {color: red}</style>",
            "<template><table></table></template>",
            "<form></form>",
            "<table><form></form></table>",
            "<table><input type=hidden></table>",
            "<html onload=alert(1)></html>",
            "<head></head>",
            "<body onload=alert(1)>A</body>",
            "<!DOCTYPE html>",
            "<!-- comment -->",
            "<table><tr><td><!-- comment --></td></tr></table>",
            "<?xml version='1.0'?>",
            "<![CDATA[A]]>"
        ).forEach(this::assertFails);
    }

    @Test
    void parse_fails_on_malformed_html() {
        List.of(
            "<tr><td>A</td></tr>",
            "<table>A<tr><td>B</td></tr></table>",
            "<table><td>A</td></table>",
            "<table><tr><td>A</td></tr>",
            "<table><tr><td>A</td></tr></table></table>",
            "<table><tr><td>A</td></tr></table",
            "<table/>",
            "<b>A",
            "A</b>",
            "<b><i>A</b></i>",
            "A</br>B"
        ).forEach(this::assertFails);
    }

    private void assertParsed(String expected, String html) {
        Assertions.assertEquals(expected, parser.parse(html).toString());
    }

    private void assertFails(String html) {
        Assertions.assertThrows(Exn.class, () -> System.out.println("NOT REJECTED: " + parser.parse(html)), html);
    }
}

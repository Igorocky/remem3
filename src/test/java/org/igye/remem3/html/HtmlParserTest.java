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
                <table>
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
            "<table><tbody><tr><td>A</td></tr></tbody></table>",
            "<table><tr><td>A</td></tr></table>"
        );
    }

    @Test
    void parse_nested_table() {
        assertParsed(
            "<table><tbody><tr><td>"
                + "<table><tbody><tr><td>A</td></tr></tbody></table>"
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
    void parse_deeply_nested_lists_and_divs_does_not_overflow_stack() {
        int depth = 20_000;
        List.of(
            "<div>".repeat(depth) + "A" + "</div>".repeat(depth),
            "<span>".repeat(depth) + "A" + "</span>".repeat(depth),
            "<ul><li>".repeat(depth) + "A" + "</li></ul>".repeat(depth)
        ).forEach(html -> {
            try {
                parser.parse(html).toString();
            } catch (Exn _) {
                //a rejection is fine too
            }
        });
    }

    @Test
    void parse_text_around_table() {
        assertParsed(
            "Before\n  1\n<table><tbody><tr><td>A</td></tr></tbody></table>\nAfter",
            "Before\n  1\n<table><tr><td>A</td></tr></table>\nAfter"
        );
    }

    @Test
    void parse_text_formatting_inside_cell() {
        assertParsed(
            "<table><tbody><tr>"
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
    void parse_lists() {
        assertParsed(
            "<ul>\n  <li>a <b>b</b></li>\n  <li></li>\n</ul>",
            "<ul>\n  <li>a <b>b</b></li>\n  <li></li>\n</ul>"
        );
        assertParsed("<ol><li>a</li><li>b</li></ol>", "<OL><li>a</li><li>b</li></OL>");
        assertParsed(
            "<ol><li>a<ul><li>b</li><li>c</li></ul></li><li>d</li></ol>",
            "<ol><li>a<ul><li>b</li><li>c</li></ul></li><li>d</li></ol>"
        );
    }

    @Test
    void parse_adds_missing_closing_li() {
        assertParsed("<ul><li>a</li><li>b</li></ul>", "<ul><li>a<li>b</ul>");
    }

    @Test
    void parse_start_attribute() {
        assertParsed("<ol start=\"3\"><li>a</li></ol>", "<ol start=3><li>a</li></ol>");
        assertParsed("<ol start=\"-1\"><li>a</li></ol>", "<ol start='-1'><li>a</li></ol>");
    }

    @Test
    void parse_class_attribute() {
        assertParsed(
            "<div class=\"a b-1\"><span class=\"c_d\">e</span><hr class=\"f\"/></div>",
            "<div class='a b-1'><span class=c_d>e</span><hr class='f'></div>"
        );
    }

    @Test
    void parse_class_attribute_of_table() {
        assertParsed(
            "<table class=\"c\"><tbody><tr><td class=\"d\">A</td></tr></tbody></table>",
            "<table class='c'><tr><td class='d'>A</td></tr></table>"
        );
    }

    @Test
    void parse_span_and_div() {
        assertParsed(
            "a<span>b</span>c<div>d <span></span><div>e &lt; f</div></div><div></div>",
            "a<span>b</span>c<div>d <span></span><div>e &lt; f</div></div><div></div>"
        );
    }

    @Test
    void parse_paragraphs() {
        assertParsed(
            "<p class=\"c\">a <b>b</b><br/>c</p>\n<p></p><div><p>d</p></div>",
            "<p class='c'>a <b>b</b><br>c</p>\n<p></p><div><p>d</p></div>"
        );
    }

    @Test
    void parse_adds_missing_closing_p() {
        assertParsed("<p>a</p><p>b</p><ul><li>c</li></ul>", "<p>a<p>b<ul><li>c</li></ul>");
    }

    @Test
    void parse_pre() {
        assertParsed(
            "a<pre class=\"c\">  x &lt; y\n\n    <b>z</b>\n</pre>b<pre></pre>",
            "a<pre class='c'>  x &lt; y\n\n    <b>z</b>\n</pre>b<pre></pre>"
        );
    }

    @Test
    void parse_pre_with_leading_line_breaks() {
        assertParsed("<pre>a</pre>", "<pre>\na</pre>");
        assertParsed("<pre>\n\na</pre>", "<pre>\n\na</pre>");
    }

    @Test
    void parse_horizontal_line() {
        assertParsed("a<hr/>b<hr/><div>c<hr/></div>", "a<hr>b<hr/><div>c<hr></div>");
    }

    @Test
    void parse_lists_and_blocks_inside_cell() {
        assertParsed(
            "<table><tbody><tr>"
                + "<td><ul><li>a</li></ul><hr/><div><span>b</span></div></td></tr></tbody></table>",
            "<table><tr><td><ul><li>a</li></ul><hr><div><span>b</span></div></td></tr></table>"
        );
    }

    @Test
    void parse_escapes_text() {
        assertParsed(
            "<table><tbody><tr>"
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
            "<br onclick='alert(1)'>",
            "<ul onclick='alert(1)'><li>A</li></ul>",
            "<ol style='color:red'><li>A</li></ol>",
            "<ol start='x'><li>A</li></ol>",
            "<ol start=''><li>A</li></ol>",
            "<ol start='1.5'><li>A</li></ol>",
            "<div class='a&quot;b'>A</div>",
            "<div class='a;b'>A</div>",
            "<span style='color:red'>A</span>",
            "<div onclick='alert(1)'>A</div>",
            "<hr onclick='alert(1)'>",
            "<pre style='color:red'>A</pre>",
            "<p style='color:red'>A</p>",
            "<p><script>alert(1)</script></p>",
            "<pre><script>alert(1)</script></pre>",
            "<b><script>alert(1)</script></b>",
            "<ul><li><script>alert(1)</script></li></ul>",
            "<div><img src=x onerror=alert(1)></div>",
            "<span><a href='javascript:alert(1)'>A</a></span>",
            "<code><img src=x onerror=alert(1)></code>",
            "<strong>A</strong>",
            "<table><tr><td><svg onload=alert(1)></svg></td></tr></table>",
            "<table><colgroup><col></colgroup><tr><td>A</td></tr></table>",
            "<table onclick='alert(1)'><tr><td>A</td></tr></table>",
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
            "A</br>B",
            "<ul><li>A</li>",
            "<ul><li>A</li></ol>",
            "A</li>",
            "<div>A",
            "A</div>",
            "<div/>",
            "<pre>A",
            "A</p>",
            "<p><div>A</div></p>",
            "<p><ul><li>A</li></ul></p>",
            "<p><pre>A</pre></p>",
            "<p><hr></p>",
            "<p><table><tr><td>A</td></tr></table></p>",
            "A</pre>",
            "<span>A",
            "<div><span>A</div></span>",
            "A</hr>B"
        ).forEach(this::assertFails);
    }

    private void assertParsed(String expected, String html) {
        Assertions.assertEquals(expected, parser.parse(html).toString());
    }

    private void assertFails(String html) {
        Assertions.assertThrows(Exn.class, () -> System.out.println("NOT REJECTED: " + parser.parse(html)), html);
    }
}

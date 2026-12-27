package org.igye.remem3.web;

import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.igye.remem3.app.Settings;
import org.igye.remem3.html.HtmlBuilder;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.DigestUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

@RequiredArgsConstructor
@RestController
public class CustomCssController {
    private static final MediaType TEXT_CSS = new MediaType("text", "css", StandardCharsets.UTF_8);

    private final Settings settings;

    /**
     * The file is read on each request, so its changes are visible after reloading a page.
     * The ETag lets browsers reuse the cached content while the file is not changed.
     */
    @GetMapping(HtmlBuilder.CUSTOM_CSS_PATH)
    public ResponseEntity<byte[]> getCustomCss() throws IOException {
        String file = settings.getCustomCssFile();
        byte[] css = StringUtils.isBlank(file) ? new byte[0] : Files.readAllBytes(Path.of(file));
        return ResponseEntity
            .ok()
            .contentType(TEXT_CSS)
            .cacheControl(CacheControl.noCache())
            .eTag("\"" + DigestUtils.md5DigestAsHex(css) + "\"")
            .body(css);
    }
}

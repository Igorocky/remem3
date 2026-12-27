package org.igye.remem3.app.impl;

import org.igye.remem3.app.Settings;
import org.igye.remem3.app.spring.AppProps;
import org.igye.remem3.utils.Exn;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

class SettingsImplTest {
    @TempDir
    private Path dir;

    @Test
    void load_custom_css_file() throws IOException {
        Path css = Files.createFile(dir.resolve("custom.css"));

        Assertions.assertEquals("", loadWithCustomCss(null).getCustomCssFile());
        Assertions.assertEquals("", loadWithCustomCss(" ").getCustomCssFile());
        Assertions.assertEquals(css.toString(), loadWithCustomCss(" " + css + " ").getCustomCssFile());
        Assertions.assertThrows(Exn.class, () -> loadWithCustomCss(dir.resolve("absent.css").toString()));
        Assertions.assertThrows(Exn.class, () -> loadWithCustomCss(dir.toString()));
    }

    private Settings loadWithCustomCss(String customCssFile) {
        return SettingsImpl.load(
            AppProps.builder()
                .languages(List.of("EN"))
                .directoriesWithCards(List.of(dir.toString()))
                .cacheFile("cache")
                .beansFile("beans")
                .cardEditor("editor")
                .customCssFile(customCssFile)
                .build()
        );
    }

    @Test
    void removeExtension() {
        Assertions.assertEquals("abc", SettingsImpl.removeExtension("abc"));
        Assertions.assertEquals("abc", SettingsImpl.removeExtension("abc."));
        Assertions.assertEquals("abc", SettingsImpl.removeExtension("abc.t"));
        Assertions.assertEquals("abc", SettingsImpl.removeExtension("abc.txt"));
        Assertions.assertEquals("", SettingsImpl.removeExtension(".txt"));
        Assertions.assertEquals("abc.def", SettingsImpl.removeExtension("abc.def.txt"));
    }
}
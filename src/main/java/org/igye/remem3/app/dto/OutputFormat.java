package org.igye.remem3.app.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.igye.remem3.utils.Exn;

import java.util.Arrays;
import java.util.stream.Collectors;

@RequiredArgsConstructor
public enum OutputFormat {
    PLAIN_TEXT("text"), HTML("html");

    @Getter
    private final String shortName;

    public static OutputFormat fromShortName(String shortName) {
        for (OutputFormat format : values()) {
            if (format.shortName.equals(shortName)) {
                return format;
            }
        }
        throw new Exn("Unsupported output format '%s'. Supported formats: %s.".formatted(
            shortName,
            Arrays.stream(values()).map(OutputFormat::getShortName).collect(Collectors.joining(", "))
        ));
    }
}

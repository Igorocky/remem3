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
        return Arrays.stream(values())
            .filter(format -> format.shortName.equals(shortName))
            .findFirst()
            .orElseThrow(() -> new Exn("Unsupported output format '%s'. Supported formats: %s.".formatted(
                shortName,
                Arrays.stream(values()).map(OutputFormat::getShortName).collect(Collectors.joining(", "))
            )));
    }
}

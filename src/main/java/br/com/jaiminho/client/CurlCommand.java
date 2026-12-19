package br.com.jaiminho.client;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public final class CurlCommand {
    private CurlCommand() {}

    public static Snippet format(RequestClient.Prepared request) {
        var http = request.request();
        List<Part> parts = new ArrayList<>();
        parts.add(new Part("curl", Kind.EXECUTABLE));
        parts.add(new Part(" --globoff", Kind.OPTION));
        if (http.method().equals("HEAD") && request.body().isEmpty()) {
            parts.add(new Part(" --head", Kind.OPTION));
        } else {
            addArgument(parts, "--request", http.method());
        }
        addArgument(parts, "--url", http.uri().toASCIIString());
        http.headers().map().forEach((header, values) -> values.forEach(value -> addLine(parts, "--header",
                value.isEmpty() ? header + ";" : header + ": " + value)));
        if (!request.body().isEmpty()) {
            if (http.headers().firstValue("Content-Type").isEmpty()) {
                addLine(parts, "--header", "Content-Type:");
            }
            addLine(parts, "--data-raw", request.body());
        }
        String text = parts.stream().map(Part::text).collect(Collectors.joining());
        return new Snippet(text, List.copyOf(parts));
    }

    private static void addLine(List<Part> parts, String option, String value) {
        parts.add(new Part(" \\\n ", Kind.CONTINUATION));
        addArgument(parts, option, value);
    }

    private static void addArgument(List<Part> parts, String option, String value) {
        parts.add(new Part(" " + option, Kind.OPTION));
        parts.add(new Part(" " + quote(value), Kind.ARGUMENT));
    }

    private static String quote(String value) {
        return "'" + value.replace("'", "'\"'\"'") + "'";
    }

    public enum Kind { EXECUTABLE, OPTION, ARGUMENT, CONTINUATION }

    public record Part(String text, Kind kind) {}
    public record Snippet(String text, List<Part> parts) {}
}

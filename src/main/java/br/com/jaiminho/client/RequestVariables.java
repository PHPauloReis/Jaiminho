package br.com.jaiminho.client;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class RequestVariables {
    private static final String NAME = "[A-Za-z0-9_.-]+";
    private static final Pattern VALID_NAME = Pattern.compile(NAME);
    private static final Pattern TOKEN = Pattern.compile("\\{\\{\\s*(" + NAME + ")\\s*}}");
    private static final Pattern QUERY_TOKEN = Pattern.compile(TOKEN.pattern()
            + "|%7b%7b(?:%20|\\+)*(" + NAME + ")(?:%20|\\+)*%7d%7d", Pattern.CASE_INSENSITIVE);

    private final Map<String, String> values;

    RequestVariables(Map<String, String> values) {
        this.values = values;
    }

    public static boolean validName(String name) {
        return VALID_NAME.matcher(name).matches();
    }

    public static Stream<Reference> referencesInUrl(String url) {
        return QUERY_TOKEN.matcher(url).results()
                .map(match -> new Reference(match.start(), match.end(), nameOf(match)));
    }

    public static String encodeQueryTemplate(String template) {
        return replaceTokens(template, TOKEN, RequestVariables::encode, MatchResult::group);
    }

    String resolve(String template) {
        return replaceTokens(template, TOKEN, text -> text, this::valueOfToken);
    }

    String resolveUrl(String template) {
        String[] parts = template.strip().split("#", 2)[0].split("\\?", 2);
        String address = resolve(parts[0]).split("#", 2)[0];
        if (parts.length == 1) {
            return address;
        }
        String query = replaceTokens(parts[1], QUERY_TOKEN, text -> text, token -> encode(valueOfToken(token)));
        if (!address.contains("?")) {
            return address + "?" + query;
        }
        String separator = address.endsWith("?") || address.endsWith("&") ? "" : "&";
        return address + separator + query;
    }

    private String valueOfToken(MatchResult match) {
        String name = nameOf(match);
        String value = values.get(name);
        if (value == null) {
            throw new IllegalArgumentException("A variável {{" + name + "}} não está definida no ambiente ativo.");
        }
        return value;
    }

    private static String nameOf(MatchResult match) {
        return match.group(1) == null ? match.group(2) : match.group(1);
    }

    private static String replaceTokens(String value, Pattern pattern, Function<String, String> literal,
                                        Function<MatchResult, String> token) {
        var matcher = pattern.matcher(value);
        StringBuilder result = new StringBuilder();
        int from = 0;
        while (matcher.find()) {
            result.append(literal.apply(value.substring(from, matcher.start())));
            result.append(token.apply(matcher));
            from = matcher.end();
        }
        return result.append(literal.apply(value.substring(from))).toString();
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }

    public record Reference(int start, int end, String name) {}
}

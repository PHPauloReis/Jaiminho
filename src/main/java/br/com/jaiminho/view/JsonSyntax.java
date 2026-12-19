package br.com.jaiminho.view;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

final class JsonSyntax {
    private static final Pattern TOKEN = Pattern.compile(
            "\"(?:[^\"\\\\\\r\\n]|\\\\.)*+\"|-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?|\\b(?:true|false|null)\\b");

    private JsonSyntax() {}

    static boolean looksLikeJson(String body) {
        String text = body.strip();
        return text.startsWith("{") || text.startsWith("[") || TOKEN.matcher(text).matches();
    }

    static List<Token> tokens(String source, int limit) {
        var matcher = TOKEN.matcher(source);
        List<Token> tokens = new ArrayList<>();
        while (matcher.find()) {
            Kind kind = switch (source.charAt(matcher.start())) {
                case '"' -> isKey(source, matcher.end()) ? Kind.KEY : Kind.STRING;
                case 't', 'f' -> Kind.BOOLEAN;
                case 'n' -> Kind.NULL;
                default -> Kind.NUMBER;
            };
            tokens.add(new Token(matcher.start(), matcher.end(), kind));
            if (tokens.size() > limit) {
                break;
            }
        }
        return tokens;
    }

    private static boolean isKey(String source, int end) {
        while (end < source.length() && Character.isWhitespace(source.charAt(end))) {
            end++;
        }
        return end < source.length() && source.charAt(end) == ':';
    }

    enum Kind {
        KEY("json-key", "#235e9f"),
        STRING("json-string", "#8c481e"),
        NUMBER("json-number", "#147451"),
        BOOLEAN("json-boolean", "#5742ab"),
        NULL("json-null", "#98385f");

        final String style;
        final int argb;

        Kind(String style, String color) {
            this.style = style;
            this.argb = 0xff000000 | Integer.parseInt(color.substring(1), 16);
        }
    }

    record Token(int start, int end, Kind kind) {}
}

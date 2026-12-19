package br.com.jaiminho.view;

import br.com.jaiminho.model.RequestDraft;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

final class QueryParameters {
    private QueryParameters() {}

    static String queryOf(String url) {
        return Address.parse(url).query();
    }

    static String updateUrl(String url, List<RequestDraft.Field> fields) {
        Address address = Address.parse(url);
        Map<Parameter, ArrayDeque<String>> original = new HashMap<>();
        for (String entry : entries(address.query())) {
            original.computeIfAbsent(Parameter.parse(entry), ignored -> new ArrayDeque<>()).add(entry);
        }

        StringJoiner query = new StringJoiner("&");
        for (RequestDraft.Field field : fields) {
            if (isIncluded(field)) {
                Parameter parameter = new Parameter(field.key(), field.value());
                var matches = original.get(parameter);
                String entry = matches == null ? null : matches.pollFirst();
                query.add(entry == null ? encode(parameter.key()) + "=" + encode(parameter.value()) : entry);
            }
        }
        if (query.length() == 0) {
            return address.base() + address.fragment();
        }
        return address.base() + "?" + query + address.fragment();
    }

    static List<RequestDraft.Field> read(String query, List<RequestDraft.Field> current) {
        Map<String, ArrayDeque<String>> descriptions = new HashMap<>();
        List<RequestDraft.Field> excluded = new ArrayList<>();
        for (RequestDraft.Field field : current) {
            if (isIncluded(field)) {
                descriptions.computeIfAbsent(field.key(), ignored -> new ArrayDeque<>()).add(field.description());
            } else {
                excluded.add(field);
            }
        }

        List<RequestDraft.Field> fields = new ArrayList<>();
        for (String entry : entries(query)) {
            Parameter parameter = Parameter.parse(entry);
            var matches = descriptions.get(parameter.key());
            String description = matches == null || matches.isEmpty() ? "" : matches.removeFirst();
            fields.add(new RequestDraft.Field(true, parameter.key(), parameter.value(), description));
        }
        fields.addAll(excluded);
        return fields;
    }

    private static List<String> entries(String query) {
        return Arrays.stream(query.split("&")).filter(entry -> !entry.isEmpty()).toList();
    }

    private static boolean isIncluded(RequestDraft.Field field) {
        return field.enabled() && !(field.key().isEmpty() && field.value().isEmpty());
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String decode(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException exception) {
            // A edição da URL pode deixar um escape percentual incompleto.
            return value;
        }
    }

    private record Parameter(String key, String value) {
        static Parameter parse(String entry) {
            String[] parts = entry.split("=", 2);
            return new Parameter(decode(parts[0]), parts.length == 2 ? decode(parts[1]) : "");
        }
    }

    private record Address(String base, String query, String fragment) {
        static Address parse(String url) {
            String[] fragmentParts = url.split("#", 2);
            String[] queryParts = fragmentParts[0].split("\\?", 2);
            return new Address(queryParts[0], queryParts.length == 2 ? queryParts[1] : "",
                    fragmentParts.length == 2 ? "#" + fragmentParts[1] : "");
        }
    }
}

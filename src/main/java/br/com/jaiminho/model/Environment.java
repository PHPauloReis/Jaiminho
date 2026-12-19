package br.com.jaiminho.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record Environment(long id, String name, Map<String, String> variables) {
    public Environment {
        variables = Collections.unmodifiableMap(new LinkedHashMap<>(variables));
    }

    @Override
    public String toString() {
        return name;
    }
}

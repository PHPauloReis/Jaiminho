package br.com.jaiminho.client;

import br.com.jaiminho.model.RequestDraft;
import br.com.jaiminho.model.RequestResult;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

public final class RequestClient {
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public CompletableFuture<RequestResult> send(RequestDraft draft) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(address(draft.url()))
                .timeout(Duration.ofSeconds(30));
        for (RequestDraft.Field field : draft.headers()) {
            if (isConfigured(field)) {
                try {
                    builder.header(field.key().strip(), field.value());
                } catch (IllegalArgumentException exception) {
                    throw new IllegalArgumentException("Há um cabeçalho inválido ou reservado na requisição.");
                }
            }
        }
        if (RequestDraft.BEARER_AUTH.equals(draft.authType())) {
            addBearerToken(builder, draft.token().strip());
        }
        HttpRequest.BodyPublisher body = draft.body().isEmpty()
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(draft.body());
        HttpRequest request = builder.method(draft.method(), body).build();

        long startedAt = System.nanoTime();
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> new RequestResult(response, Duration.ofNanos(System.nanoTime() - startedAt)));
    }

    private static URI address(String url) {
        URI base;
        try {
            base = URI.create(url.strip());
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("A URL contém caracteres inválidos.");
        }
        if (base.getHost() == null || !isHttp(base.getScheme())) {
            throw new IllegalArgumentException("Informe uma URL completa começando com http:// ou https://.");
        }

        return URI.create(base.toASCIIString().split("#", 2)[0]);
    }

    private static boolean isHttp(String scheme) {
        return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
    }

    private static boolean isConfigured(RequestDraft.Field field) {
        return field.enabled() && !field.key().isBlank();
    }

    private static void addBearerToken(HttpRequest.Builder builder, String token) {
        if (token.isEmpty()) {
            throw new IllegalArgumentException("Informe o token Bearer na aba Autorização.");
        }
        try {
            builder.setHeader("Authorization", "Bearer " + token);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("O token Bearer contém caracteres inválidos.");
        }
    }
}

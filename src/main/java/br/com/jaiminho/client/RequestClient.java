package br.com.jaiminho.client;

import br.com.jaiminho.model.RequestDraft;
import br.com.jaiminho.model.RequestResult;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;

public final class RequestClient {
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public Prepared prepare(RequestDraft draft, Map<String, String> variables) {
        long startedAt = System.nanoTime();
        var resolver = new RequestVariables(variables);
        HttpRequest.Builder builder = HttpRequest.newBuilder(address(resolver.resolveUrl(draft.url())))
                .timeout(Duration.ofSeconds(30));
        for (RequestDraft.Field field : draft.headers()) {
            if (isConfigured(field)) {
                String name = resolver.resolve(field.key()).strip();
                String value = resolver.resolve(field.value());
                try {
                    builder.header(name, value);
                } catch (IllegalArgumentException exception) {
                    throw new IllegalArgumentException("Há um cabeçalho inválido ou reservado na requisição.");
                }
            }
        }
        if (RequestDraft.BEARER_AUTH.equals(draft.authType())) {
            addBearerToken(builder, resolver.resolve(draft.token()).strip());
        }
        String content = resolver.resolve(draft.body());
        HttpRequest.BodyPublisher body = content.isEmpty()
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(content);
        HttpRequest request = builder.method(draft.method(), body).build();
        return new Prepared(request, content, Duration.ofNanos(System.nanoTime() - startedAt));
    }

    public CompletableFuture<RequestResult> send(Prepared request) {
        var headersAt = new AtomicLong();
        var textHandler = HttpResponse.BodyHandlers.ofString();
        long startedAt = System.nanoTime();
        return client.sendAsync(request.request(), info -> {
            headersAt.set(System.nanoTime());
            return textHandler.apply(info);
        }).thenApply(response -> {
            long completedAt = System.nanoTime();
            long receivedHeadersAt = headersAt.get();
            var timing = new RequestResult.Timing(request.preparation(), Duration.ofNanos(receivedHeadersAt - startedAt),
                    Duration.ofNanos(completedAt - receivedHeadersAt));
            return new RequestResult(response.statusCode(), response.headers(), response.body(),
                    request.preparation().plusNanos(completedAt - startedAt), timing);
        });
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

    public record Prepared(HttpRequest request, String body, Duration preparation) {}
}

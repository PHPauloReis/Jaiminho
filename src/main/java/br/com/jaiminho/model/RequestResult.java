package br.com.jaiminho.model;

import java.net.http.HttpHeaders;
import java.time.Duration;

public record RequestResult(int statusCode, HttpHeaders headers, String body, Duration duration, Timing timing) {
    public record Timing(Duration preparation, Duration untilHeaders, Duration body) {}
}

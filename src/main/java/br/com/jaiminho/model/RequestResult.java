package br.com.jaiminho.model;

import java.net.http.HttpResponse;
import java.time.Duration;

public record RequestResult(HttpResponse<String> response, Duration duration) {}

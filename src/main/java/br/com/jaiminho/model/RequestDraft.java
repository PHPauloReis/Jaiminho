package br.com.jaiminho.model;

import br.com.jaiminho.model.WorkspaceCatalog.RequestSummary;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public final class RequestDraft {
    public static final String NO_AUTH = "Sem autenticação";
    public static final String BEARER_AUTH = "Bearer Token";

    private String name;
    private RequestSummary saved;
    private final ObservableList<Field> parameters = FXCollections.observableArrayList();
    private final ObservableList<Field> headers = FXCollections.observableArrayList();
    private final BooleanProperty sending = new SimpleBooleanProperty();
    private String method;
    private String url;
    private String authType = NO_AUTH;
    private String token = "";
    private String body = "";
    private RequestResult result;
    private String error;

    public RequestDraft(String name, String method, String url) {
        this.name = name;
        this.method = method;
        this.url = url;
    }

    public String name() {
        return name;
    }

    public RequestSummary saved() {
        return saved;
    }

    public void markSaved(RequestSummary summary) {
        saved = summary;
        name = summary.name();
    }

    public ObservableList<Field> parameters() {
        return parameters;
    }

    public ObservableList<Field> headers() {
        return headers;
    }

    public BooleanProperty sendingProperty() {
        return sending;
    }

    public String method() {
        return method;
    }

    public void setMethod(String method) {
        this.method = method;
    }

    public String url() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String authType() {
        return authType;
    }

    public void setAuthType(String authType) {
        this.authType = authType;
    }

    public String token() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String body() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public RequestResult result() {
        return result;
    }

    public String error() {
        return error;
    }

    public void setOutcome(RequestResult result, String error) {
        this.result = result;
        this.error = error;
    }

    public RequestDraft copy() {
        RequestDraft copy = new RequestDraft(name, method, url);
        copy.parameters.setAll(parameters);
        copy.headers.setAll(headers);
        copy.authType = authType;
        copy.token = token;
        copy.body = body;
        copy.result = result;
        copy.error = error;
        return copy;
    }

    public record Field(boolean enabled, String key, String value, String description) {}
}

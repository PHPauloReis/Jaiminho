package br.com.jaiminho;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

final class RequestDraft {
    static final String NO_AUTH = "Sem autenticação";
    static final String BEARER_AUTH = "Bearer Token";

    String name;
    WorkspaceRepository.RequestSummary saved;
    final ObservableList<Field> parameters = FXCollections.observableArrayList();
    final ObservableList<Field> headers = FXCollections.observableArrayList();
    final BooleanProperty sending = new SimpleBooleanProperty();
    String method;
    String url;
    String authType = NO_AUTH;
    String token = "";
    String body = "";
    RequestClient.Result result;
    String error;

    RequestDraft(String name, String method, String url) {
        this.name = name;
        this.method = method;
        this.url = url;
    }

    RequestDraft copy() {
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

    record Field(boolean enabled, String key, String value, String description) {}
}

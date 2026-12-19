package br.com.jaiminho;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

final class RequestDraft {
    final String name;
    final ObservableList<Field> parameters = FXCollections.observableArrayList();
    final ObservableList<Field> headers = FXCollections.observableArrayList();
    String method;
    String url;
    String authType = "Sem autenticação";
    String token = "";
    String body = "";
    boolean previewVisible;

    RequestDraft(String name, String method, String url) {
        this.name = name;
        this.method = method;
        this.url = url;
    }

    record Field(boolean enabled, String key, String value, String description) {}
}

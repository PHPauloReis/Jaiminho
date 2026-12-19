package br.com.jaiminho;

import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static br.com.jaiminho.RequestView.*;

final class ResponseView {
    private final StackPane content = new StackPane();
    private final Label status = label("", "response-status");
    private final Label duration = label("", "muted");
    private final Label format = label("", "format-pill");
    private final TextArea responseBody = output("Corpo da resposta");
    private final TextArea headers = output("Cabeçalhos da resposta");
    private final TextArea cookies = output("Cookies da resposta");
    private final TextField search = new TextField();
    private final Label searchResult = label("", "muted");
    private final Label messageTitle = label("", "section-title");
    private final Label messageDetail = label("", "muted");
    private final VBox message = new VBox(6, messageTitle, messageDetail);
    private TabPane responseTabs;

    VBox build() {
        HBox header = row(10, label("Resposta", "response-title"), spacer(), duration, status);
        responseTabs = tabs(tab("Corpo", body()), tab("Cabeçalhos", panel(headers)), tab("Cookies", panel(cookies)));
        VBox.setVgrow(headers, Priority.ALWAYS);
        VBox.setVgrow(cookies, Priority.ALWAYS);

        message.setAlignment(Pos.CENTER);
        messageDetail.setWrapText(true);
        content.getChildren().addAll(responseTabs, message);
        VBox.setVgrow(content, Priority.ALWAYS);
        VBox result = new VBox(8, header, content);
        result.getStyleClass().add("response-panel");
        return result;
    }

    void show(RequestDraft draft) {
        boolean hasResponse = draft.result != null;
        for (var node : List.of(responseTabs, status, duration)) {
            node.setVisible(hasResponse);
            node.setManaged(hasResponse);
        }
        message.setVisible(!hasResponse);
        message.setManaged(!hasResponse);

        if (hasResponse) {
            render(draft.result);
        } else if (draft.sending.get()) {
            messageTitle.setText("Enviando requisição…");
            messageDetail.setText("Aguardando a resposta do servidor.");
        } else if (draft.error != null) {
            messageTitle.setText("Falha no envio");
            messageDetail.setText(draft.error);
        } else {
            messageTitle.setText("Aguardando envio");
            messageDetail.setText("Use Enviar para executar a requisição.");
        }
    }

    private void render(RequestClient.Result result) {
        HttpResponse<String> response = result.response();
        int code = response.statusCode();
        status.setText(Integer.toString(code));
        status.getStyleClass().removeAll("status-error", "status-neutral");
        if (code >= 400) {
            status.getStyleClass().add("status-error");
        } else if (code < 200 || code >= 300) {
            status.getStyleClass().add("status-neutral");
        }
        duration.setText(result.duration().toMillis() + " ms");
        format.setText(response.headers().firstValue("Content-Type")
                .map(value -> value.split(";", 2)[0].strip()).orElse("Corpo"));
        responseBody.setText(response.body());
        headers.setText(response.headers().map().entrySet().stream()
                .flatMap(header -> header.getValue().stream().map(value -> header.getKey() + ": " + value))
                .collect(Collectors.joining("\n")));
        var receivedCookies = response.headers().allValues("Set-Cookie");
        cookies.setText(receivedCookies.isEmpty() ? "Nenhum cookie recebido." : String.join("\n", receivedCookies));

        responseTabs.getSelectionModel().selectFirst();
        search.clear();
        searchResult.setText("");
        responseBody.positionCaret(0);
        responseBody.setScrollTop(0);
    }

    private VBox body() {
        search.setPromptText("Buscar na resposta");
        search.setAccessibleText("Buscar no corpo da resposta");
        search.setPrefColumnCount(15);
        search.textProperty().addListener(observable -> find(0));
        search.setOnAction(event -> find(responseBody.getSelection().getEnd()));

        Button copy = button("Copiar", "secondary-button");
        copy.setOnAction(event -> {
            ClipboardContent data = new ClipboardContent();
            data.putString(responseBody.getText());
            Clipboard.getSystemClipboard().setContent(data);
        });
        HBox toolbar = row(9, format, searchResult, spacer(), search, copy);
        VBox.setVgrow(responseBody, Priority.ALWAYS);
        return panel(toolbar, responseBody);
    }

    private void find(int offset) {
        String query = search.getText().toLowerCase(Locale.ROOT);
        String value = responseBody.getText().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            responseBody.deselect();
            searchResult.setText("");
            return;
        }
        int match = value.indexOf(query, offset);
        if (match < 0) {
            match = value.indexOf(query);
        }
        if (match < 0) {
            responseBody.deselect();
            searchResult.setText("Sem resultados");
        } else {
            responseBody.selectRange(match, match + query.length());
            searchResult.setText("Ocorrência encontrada");
        }
    }

    private static TextArea output(String description) {
        TextArea area = new TextArea();
        area.setEditable(false);
        area.setAccessibleText(description);
        area.getStyleClass().add("code-editor");
        return area;
    }
}

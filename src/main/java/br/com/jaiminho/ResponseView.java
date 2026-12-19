package br.com.jaiminho;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Locale;

import static br.com.jaiminho.RequestView.*;

final class ResponseView {
    private final StackPane content = new StackPane();
    private final Label status = label("", "response-status");
    private final Label duration = label("", "muted");
    private final Label format = label("", "format-pill");
    private final TextArea responseBody = output("Corpo da resposta");
    private final TableView<Header> headers = new TableView<>();
    private final Tab headersTab = new Tab("Cabeçalhos (0)");
    private final TextArea cookies = output("Cookies da resposta");
    private final TextField search = new TextField();
    private final Label searchResult = label("", "muted");
    private final Label messageTitle = label("", "section-title");
    private final Label messageDetail = label("", "muted");
    private final VBox message = new VBox(6, messageTitle, messageDetail);
    private TabPane responseTabs;

    VBox build() {
        HBox header = row(10, label("Resposta", "response-title"), spacer(), duration, status);
        headersTab.setContent(headersPanel());
        responseTabs = tabs(tab("Corpo", body()), headersTab, tab("Cookies", panel(cookies)));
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
        headers.getItems().setAll(response.headers().map().entrySet().stream()
                .flatMap(entry -> entry.getValue().stream().map(value -> new Header(entry.getKey(), value)))
                .toList());
        headersTab.setText("Cabeçalhos (" + headers.getItems().size() + ")");
        headers.getSelectionModel().clearSelection();
        headers.scrollTo(0);
        var receivedCookies = response.headers().allValues("Set-Cookie");
        cookies.setText(receivedCookies.isEmpty() ? "Nenhum cookie recebido." : String.join("\n", receivedCookies));

        search.clear();
        searchResult.setText("");
        responseBody.positionCaret(0);
        responseBody.setScrollTop(0);
    }

    private VBox headersPanel() {
        headers.getStyleClass().add("response-headers");
        headers.setAccessibleText("Cabeçalhos da resposta");
        headers.setPlaceholder(label("Nenhum cabeçalho recebido.", "muted"));
        headers.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        headers.setFixedCellSize(32);

        TableColumn<Header, String> name = new TableColumn<>("Cabeçalho");
        name.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().name()));
        name.setPrefWidth(260);
        name.setMinWidth(120);
        name.getStyleClass().add("header-name");

        TableColumn<Header, String> value = new TableColumn<>("Valor");
        value.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().value()));
        value.setMinWidth(160);
        value.setCellFactory(column -> new TableCell<>() {
            private final Tooltip fullValue = new Tooltip();

            {
                fullValue.setWrapText(true);
                fullValue.setMaxWidth(540);
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : item);
                fullValue.setText(empty ? "" : item);
                setTooltip(empty ? null : fullValue);
            }
        });
        headers.getColumns().setAll(List.of(name, value));
        headers.getColumns().forEach(column -> column.setReorderable(false));

        MenuItem copyValue = new MenuItem("Copiar valor");
        copyValue.disableProperty().bind(headers.getSelectionModel().selectedItemProperty().isNull());
        copyValue.setOnAction(event -> copySelectedHeaderValue());
        headers.setContextMenu(new ContextMenu(copyValue));
        headers.setOnKeyPressed(event -> {
            if (event.isShortcutDown() && event.getCode() == KeyCode.C) {
                copySelectedHeaderValue();
                event.consume();
            }
        });
        VBox.setVgrow(headers, Priority.ALWAYS);
        return panel(headers);
    }

    private void copySelectedHeaderValue() {
        Header selected = headers.getSelectionModel().getSelectedItem();
        if (selected != null) {
            copyText(selected.value());
        }
    }

    private VBox body() {
        search.setPromptText("Buscar na resposta");
        search.setAccessibleText("Buscar no corpo da resposta");
        search.setPrefColumnCount(15);
        search.textProperty().addListener(observable -> find(0));
        search.setOnAction(event -> find(responseBody.getSelection().getEnd()));

        Button copy = button("Copiar", "secondary-button");
        copy.setOnAction(event -> copyText(responseBody.getText()));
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

    private static void copyText(String text) {
        ClipboardContent data = new ClipboardContent();
        data.putString(text);
        Clipboard.getSystemClipboard().setContent(data);
    }

    private record Header(String name, String value) {}
}

package br.com.jaiminho.view;

import br.com.jaiminho.model.RequestDraft;
import br.com.jaiminho.model.RequestResult;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;

import java.util.List;
import java.util.function.Function;
import java.util.regex.Pattern;

import static br.com.jaiminho.view.RequestView.*;

final class ResponseView {
    private final StackPane content = new StackPane();
    private final Label title = label("Resposta", "response-title");
    private final Button status = button("", "response-status");
    private final Button duration = button("", "response-duration");
    private final Label format = label("", "format-pill");
    private final TextArea responseBody = output("Corpo da resposta");
    private final JsonBodyView jsonBody = new JsonBodyView();
    private final ToggleButton original = new ToggleButton("Texto original");
    private final TableView<Header> headers = new TableView<>();
    private final Tab headersTab = new Tab("Cabeçalhos (0)");
    private final TextArea cookies = output("Cookies da resposta");
    private final TextField search = new TextField();
    private final Label searchResult = label("", "muted");
    private final Label messageTitle = label("", "section-title");
    private final Label messageDetail = label("", "muted");
    private final VBox message = new VBox(6, messageTitle, messageDetail);
    private final Button save = button("Salvar resposta", "secondary-button");
    private TabPane responseTabs;
    private String receivedBody = "";
    private int matchStart = -1;
    private int matchEnd;

    VBox build(Runnable saveResponse) {
        status.setAccessibleText("Ver detalhes do status HTTP");
        duration.setAccessibleText("Ver detalhes do tempo de resposta");
        save.setOnAction(event -> saveResponse.run());
        HBox header = row(10, title, spacer(), duration, status, save);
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
        boolean hasResponse = draft.result() != null;
        title.setText("Resposta");
        setResponseVisible(hasResponse);
        save.setVisible(hasResponse);
        save.setManaged(hasResponse);
        save.setDisable(!hasResponse || draft.saved() == null);
        if (hasResponse) {
            render(draft.result());
        } else if (draft.sendingProperty().get()) {
            messageTitle.setText("Enviando requisição…");
            messageDetail.setText("Aguardando a resposta do servidor.");
        } else if (draft.error() != null) {
            messageTitle.setText("Falha no envio");
            messageDetail.setText(draft.error());
        } else {
            messageTitle.setText("Aguardando envio");
            messageDetail.setText("Use Enviar para executar a requisição.");
        }
    }

    void showSaved(String name, RequestResult result) {
        title.setText(name);
        setResponseVisible(true);
        save.setVisible(false);
        save.setManaged(false);
        save.setDisable(true);
        render(result);
    }

    private void setResponseVisible(boolean visible) {
        for (var node : List.of(responseTabs, status, duration)) {
            node.setVisible(visible);
            node.setManaged(visible);
        }
        message.setVisible(!visible);
        message.setManaged(!visible);
    }

    private void render(RequestResult result) {
        int code = result.statusCode();
        status.setText(Integer.toString(code));
        status.setOnAction(event -> ResponseDetails.showStatus(status.getScene().getWindow(), code));
        status.getStyleClass().removeAll("status-error", "status-neutral");
        if (code >= 400) {
            status.getStyleClass().add("status-error");
        } else if (code < 200 || code >= 300) {
            status.getStyleClass().add("status-neutral");
        }
        duration.setText(result.duration().toMillis() + " ms");
        duration.setOnAction(event -> ResponseDetails.showDuration(duration.getScene().getWindow(), result));
        String mediaType = result.headers().firstValue("Content-Type")
                .map(value -> value.split(";", 2)[0].strip()).orElse("Corpo");
        format.setText(mediaType);
        receivedBody = result.body();
        responseBody.setText(receivedBody);
        search.clear();
        selectMatch(-1, 0);
        original.setVisible(jsonBody.showJson(JsonBodyView.supports(mediaType) ? responseBody.getText() : ""));
        headers.getItems().setAll(result.headers().map().entrySet().stream()
                .flatMap(entry -> entry.getValue().stream().map(value -> new Header(entry.getKey(), value)))
                .toList());
        headersTab.setText("Cabeçalhos (" + headers.getItems().size() + ")");
        headers.getSelectionModel().clearSelection();
        headers.scrollTo(0);
        var receivedCookies = result.headers().allValues("Set-Cookie");
        cookies.setText(receivedCookies.isEmpty() ? "Nenhum cookie recebido." : String.join("\n", receivedCookies));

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

        headers.setContextMenu(new ContextMenu(
                headerCopyItem("Copiar chave", Header::name),
                headerCopyItem("Copiar valor", Header::value)));
        headers.setOnKeyPressed(event -> {
            if (event.isShortcutDown() && event.getCode() == KeyCode.C) {
                copySelectedHeader(Header::value);
                event.consume();
            }
        });
        VBox.setVgrow(headers, Priority.ALWAYS);
        return panel(headers);
    }

    private MenuItem headerCopyItem(String title, Function<Header, String> field) {
        MenuItem item = new MenuItem(title);
        item.disableProperty().bind(headers.getSelectionModel().selectedItemProperty().isNull());
        item.setOnAction(event -> copySelectedHeader(field));
        return item;
    }

    private void copySelectedHeader(Function<Header, String> field) {
        Header selected = headers.getSelectionModel().getSelectedItem();
        if (selected != null) {
            copyText(field.apply(selected));
        }
    }

    private VBox body() {
        search.setPromptText("Buscar na resposta");
        search.setAccessibleText("Buscar no corpo da resposta");
        search.setPrefColumnCount(15);
        search.textProperty().addListener((observable, previous, current) -> find(0));
        search.setOnAction(event -> find(matchEnd));

        Button copy = button("Copiar", "secondary-button");
        copy.setOnAction(event -> copyText(receivedBody));
        original.getStyleClass().add("original-toggle");
        original.managedProperty().bind(original.visibleProperty());
        jsonBody.visibleProperty().bind(original.visibleProperty().and(original.selectedProperty().not()));
        jsonBody.managedProperty().bind(jsonBody.visibleProperty());
        jsonBody.visibleProperty().addListener((observable, previous, visible) -> {
            if (visible) {
                jsonBody.showMatch(matchStart, matchEnd);
            }
        });
        responseBody.visibleProperty().bind(jsonBody.visibleProperty().not());
        responseBody.managedProperty().bind(responseBody.visibleProperty());
        HBox toolbar = row(9, format, original, searchResult, spacer(), search, copy);
        StackPane viewers = new StackPane(responseBody, jsonBody);
        VBox.setVgrow(viewers, Priority.ALWAYS);
        return panel(toolbar, viewers);
    }

    private void find(int offset) {
        String query = search.getText();
        if (query.isEmpty()) {
            selectMatch(-1, 0);
            searchResult.setText("");
            return;
        }
        var matches = Pattern.compile(Pattern.quote(query), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
                .matcher(responseBody.getText());
        if (matches.find(offset) || (offset > 0 && matches.find(0))) {
            selectMatch(matches.start(), matches.end());
            searchResult.setText("Ocorrência encontrada");
        } else {
            selectMatch(-1, 0);
            searchResult.setText("Sem resultados");
        }
    }

    private void selectMatch(int start, int end) {
        matchStart = start;
        matchEnd = end;
        if (start < 0) {
            responseBody.deselect();
        } else {
            responseBody.selectRange(start, end);
        }
        jsonBody.showMatch(start, end);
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

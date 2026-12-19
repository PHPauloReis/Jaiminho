package br.com.jaiminho;

import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;

import java.util.Locale;

import static br.com.jaiminho.RequestView.*;

final class ResponseView {
    private static final String USERS = """
            {
              "data": [
                { "id": 1, "nome": "Marina Costa", "ativo": true },
                { "id": 2, "nome": "Rafael Santos", "ativo": true }
              ],
              "meta": { "page": 1, "limit": 10, "total": 2 }
            }""";
    private static final String USER = """
            {
              "data": { "id": 1, "nome": "Marina Costa", "ativo": true }
            }""";

    private final StackPane content = new StackPane();
    private final Label status = label("", "response-status");
    private final Label simulated = label("Simulada", "muted");
    private final TextArea json = output("", "Corpo da resposta");
    private final TextField search = new TextField();
    private final Label searchResult = label("", "muted");
    private final VBox empty = new VBox(6, label("Aguardando envio", "section-title"),
            label("Use Enviar para visualizar uma resposta de exemplo.", "muted"));
    private TabPane responseTabs;

    VBox build() {
        HBox header = row(10, label("Resposta", "response-title"), spacer(), simulated, status);
        TextArea headers = output("Content-Type: application/json; charset=utf-8", "Cabeçalhos da resposta");
        responseTabs = tabs(tab("Corpo", body()), tab("Cabeçalhos", panel(headers)),
                tab("Cookies", panel(label("Nenhum cookie na resposta de exemplo.", "muted"))));
        VBox.setVgrow(headers, Priority.ALWAYS);

        empty.setAlignment(Pos.CENTER);
        content.getChildren().addAll(responseTabs, empty);
        VBox.setVgrow(content, Priority.ALWAYS);
        VBox result = new VBox(8, header, content);
        result.getStyleClass().add("response-panel");
        return result;
    }

    void show(RequestDraft draft) {
        boolean visible = draft.previewVisible;
        responseTabs.setVisible(visible);
        responseTabs.setManaged(visible);
        status.setVisible(visible);
        status.setManaged(visible);
        simulated.setVisible(visible);
        simulated.setManaged(visible);
        empty.setVisible(!visible);
        empty.setManaged(!visible);

        if (visible) {
            status.setText("POST".equals(draft.method) ? "201 Created" : "200 OK");
            json.setText(draft.url.strip().endsWith("/usuarios") && "GET".equals(draft.method) ? USERS : USER);
            responseTabs.getSelectionModel().selectFirst();
            search.clear();
            searchResult.setText("");
            json.positionCaret(0);
            json.setScrollTop(0);
        }
    }

    private VBox body() {
        search.setPromptText("Buscar na resposta");
        search.setAccessibleText("Buscar no corpo da resposta");
        search.setPrefColumnCount(15);
        search.textProperty().addListener(observable -> find(0));
        search.setOnAction(event -> find(json.getSelection().getEnd()));

        Button copy = button("Copiar", "secondary-button");
        copy.setOnAction(event -> {
            ClipboardContent data = new ClipboardContent();
            data.putString(json.getText());
            Clipboard.getSystemClipboard().setContent(data);
        });
        HBox toolbar = row(9, label("JSON", "format-pill"), searchResult, spacer(), search, copy);
        VBox.setVgrow(json, Priority.ALWAYS);
        return panel(toolbar, json);
    }

    private void find(int offset) {
        String query = search.getText().toLowerCase(Locale.ROOT);
        String value = json.getText().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            json.deselect();
            searchResult.setText("");
            return;
        }
        int match = value.indexOf(query, offset);
        if (match < 0) {
            match = value.indexOf(query);
        }
        if (match < 0) {
            json.deselect();
            searchResult.setText("Sem resultados");
        } else {
            json.selectRange(match, match + query.length());
            searchResult.setText("Ocorrência encontrada");
        }
    }

    private static TextArea output(String value, String description) {
        TextArea area = new TextArea(value);
        area.setEditable(false);
        area.setAccessibleText(description);
        area.getStyleClass().add("code-editor");
        return area;
    }
}

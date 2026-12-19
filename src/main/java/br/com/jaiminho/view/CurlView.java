package br.com.jaiminho.view;

import br.com.jaiminho.client.CurlCommand;
import br.com.jaiminho.client.RequestClient;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.util.Locale;
import java.util.function.Supplier;

import static br.com.jaiminho.view.RequestView.*;

final class CurlView extends VBox {
    private static final int MAX_HIGHLIGHT_LENGTH = 256_000;
    private static final int MAX_HIGHLIGHT_PARTS = 8_000;

    private final SimpleStringProperty command = new SimpleStringProperty("");
    private final TextArea plain = new TextArea();
    private final TextFlow colored = new TextFlow();
    private final ScrollPane preview = new ScrollPane();
    private final ToggleButton original = new ToggleButton("Texto original");
    private final Label feedback = label("", "muted");

    CurlView() {
        getStyleClass().add("curl-sidebar");
        setPrefWidth(300);
        setMinWidth(250);
        setSpacing(10);
        plain.setEditable(false);
        plain.setWrapText(true);
        plain.setAccessibleText("Comando cURL em texto original");
        plain.getStyleClass().add("code-editor");
        StackPane document = new StackPane(colored);
        document.setAlignment(Pos.TOP_LEFT);
        document.getStyleClass().add("curl-document");
        preview.setFitToWidth(true);
        preview.setContent(document);
        preview.setAccessibleText("Comando cURL com destaque de sintaxe");
        preview.getStyleClass().add("curl-code-view");
        original.getStyleClass().add("original-toggle");
        original.setVisible(false);
        original.managedProperty().bind(original.visibleProperty());
        preview.visibleProperty().bind(original.visibleProperty().and(original.selectedProperty().not()));
        preview.managedProperty().bind(preview.visibleProperty());
        plain.visibleProperty().bind(preview.visibleProperty().not());
        plain.managedProperty().bind(plain.visibleProperty());
        feedback.setWrapText(true);
        Button copy = button("Copiar", "secondary-button");
        copy.disableProperty().bind(command.isEmpty());
        copy.setOnAction(event -> {
            var data = new ClipboardContent();
            data.putString(command.get());
            feedback.setText(Clipboard.getSystemClipboard().setContent(data)
                    ? "cURL copiado." : "Não foi possível copiar o comando.");
        });
        StackPane viewers = new StackPane(plain, preview);
        VBox.setVgrow(viewers, Priority.ALWAYS);
        getChildren().addAll(row(7, label("cURL", "sidebar-title"), spacer(), original, copy), viewers, feedback);
    }

    void refresh(Supplier<RequestClient.Prepared> request) {
        try {
            CurlCommand.Snippet updated = CurlCommand.format(request.get());
            if (!updated.text().equals(command.get())) {
                show(updated);
            }
            feedback.setText("Comando para Bash.");
        } catch (IllegalArgumentException error) {
            command.set("");
            plain.clear();
            colored.getChildren().clear();
            original.setVisible(false);
            feedback.setText(error.getMessage());
        }
    }

    private void show(CurlCommand.Snippet snippet) {
        command.set(snippet.text());
        plain.setText(snippet.text());
        plain.positionCaret(0);
        plain.setScrollTop(0);
        preview.setVvalue(0);
        boolean highlight = snippet.text().length() <= MAX_HIGHLIGHT_LENGTH
                && snippet.parts().size() <= MAX_HIGHLIGHT_PARTS;
        colored.getChildren().clear();
        if (highlight) {
            colored.getChildren().setAll(snippet.parts().stream().map(CurlView::span).toList());
        }
        original.setVisible(highlight);
    }

    private static Text span(CurlCommand.Part part) {
        Text text = new Text(part.text());
        text.getStyleClass().add("curl-" + part.kind().name().toLowerCase(Locale.ROOT));
        return text;
    }
}

package br.com.jaiminho.view;

import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Path;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class JsonBodyView extends ScrollPane {
    private static final int MAX_LENGTH = 256_000;
    private static final int MAX_SPANS = 8_000;

    private final TextFlow code = new TextFlow();
    private final Path match = new Path();
    private final StackPane document = new StackPane(match, code);
    private int matchStart = -1;
    private int matchEnd;

    JsonBodyView() {
        getStyleClass().add("json-view");
        setAccessibleText("Corpo JSON da resposta");
        setFitToWidth(true);
        setContent(document);
        document.setAlignment(Pos.TOP_LEFT);
        document.getStyleClass().add("json-document");
        match.getStyleClass().add("json-match");
        match.setManaged(false);
        match.setMouseTransparent(true);
        match.layoutXProperty().bind(code.layoutXProperty());
        match.layoutYProperty().bind(code.layoutYProperty());
        code.widthProperty().addListener(observable -> {
            if (matchStart >= 0) {
                Platform.runLater(this::drawMatch);
            }
        });
    }

    static boolean supports(String mediaType) {
        String type = mediaType.toLowerCase(Locale.ROOT);
        return type.equals("application/json") || type.equals("text/json") || type.endsWith("+json");
    }

    boolean showJson(String body) {
        code.getChildren().clear();
        showMatch(-1, 0);
        setVvalue(0);
        if (body.isBlank() || body.length() > MAX_LENGTH) {
            return false;
        }

        var tokens = JsonSyntax.tokens(body, MAX_SPANS);
        if (tokens.size() > MAX_SPANS) {
            return false;
        }
        List<Text> spans = new ArrayList<>();
        int end = 0;
        for (var token : tokens) {
            if (spans.size() >= MAX_SPANS) {
                return false;
            }
            if (token.start() > end) {
                spans.add(text(body.substring(end, token.start()), "json-punctuation"));
            }
            spans.add(text(body.substring(token.start(), token.end()), token.kind().style));
            end = token.end();
        }
        if (end < body.length()) {
            spans.add(text(body.substring(end), "json-punctuation"));
        }
        code.getChildren().setAll(spans);
        return true;
    }

    void showMatch(int start, int end) {
        matchStart = start;
        matchEnd = end;
        if (start < 0) {
            match.getElements().clear();
        } else if (isVisible()) {
            Platform.runLater(() -> {
                drawMatch();
                double scrollable = document.getHeight() - getViewportBounds().getHeight();
                if (matchStart >= 0 && scrollable > 0) {
                    double center = match.getBoundsInParent().getCenterY() - getViewportBounds().getHeight() / 2;
                    setVvalue(Math.clamp(center / scrollable, 0, 1));
                }
            });
        }
    }

    private void drawMatch() {
        if (matchStart >= 0 && isVisible()) {
            code.layout();
            match.getElements().setAll(code.rangeShape(matchStart, matchEnd));
        }
    }

    private static Text text(String value, String style) {
        Text span = new Text(value);
        span.getStyleClass().add(style);
        return span;
    }
}

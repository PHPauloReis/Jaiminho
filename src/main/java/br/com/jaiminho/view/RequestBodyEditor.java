package br.com.jaiminho.view;

import javafx.animation.PauseTransition;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.VPos;
import javafx.scene.control.Skin;
import javafx.scene.control.TextArea;
import javafx.scene.control.skin.TextAreaSkin;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.paint.Color;
import javafx.scene.paint.ImagePattern;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Path;
import javafx.scene.text.Text;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class RequestBodyEditor extends TextArea {
    private static final int INDENT_WIDTH = 4;
    private static final String INDENT = " ".repeat(INDENT_WIDTH);

    RequestBodyEditor(String text) {
        super(text);
        getStyleClass().add("code-editor");
        setAccessibleText("Corpo da requisição");
        setPromptText("Digite o corpo da requisição");
        addEventFilter(KeyEvent.KEY_PRESSED, this::edit);
    }

    @Override
    protected Skin<?> createDefaultSkin() {
        return new SyntaxSkin(this);
    }

    private void edit(KeyEvent event) {
        if (event.isControlDown() || event.isMetaDown() || event.isAltDown()) {
            return;
        }
        if (event.getCode() == KeyCode.TAB) {
            if (event.isShiftDown() || getSelection().getLength() > 0) {
                indentLines(event.isShiftDown());
            } else {
                String source = getText();
                int caret = getCaretPosition();
                int column = 0;
                for (int index = lineStart(source, caret); index < caret; index++) {
                    column += source.charAt(index) == '\t' ? INDENT_WIDTH - column % INDENT_WIDTH : 1;
                }
                replaceSelection(" ".repeat(INDENT_WIDTH - column % INDENT_WIDTH));
            }
            event.consume();
        } else if (event.getCode() == KeyCode.ENTER) {
            if (event.isShiftDown()) {
                int end = lineEnd(getText(), getCaretPosition());
                insertBreak(end, end);
            } else {
                insertBreak(getSelection().getStart(), getSelection().getEnd());
            }
            event.consume();
        }
    }

    private void indentLines(boolean remove) {
        String source = getText();
        var selection = getSelection();
        int start = lineStart(source, selection.getStart());
        int last = selection.getEnd();
        if (last > selection.getStart() && source.charAt(last - 1) == '\n') {
            last--;
        }
        int end = lineEnd(source, last);
        List<IndentEdit> changes = new ArrayList<>();
        StringBuilder replacement = new StringBuilder();
        int position = start;
        while (true) {
            int lineEnd = lineEnd(source, position);
            int removed = remove ? indentationToRemove(source, position, lineEnd) : 0;
            if (!remove) {
                replacement.append(INDENT);
            }
            replacement.append(source, position + removed, lineEnd);
            changes.add(new IndentEdit(position, removed, remove ? 0 : INDENT_WIDTH));
            if (lineEnd >= end) {
                break;
            }
            replacement.append('\n');
            position = lineEnd + 1;
        }
        String updated = replacement.toString();
        if (updated.equals(source.substring(start, end))) {
            return;
        }
        int anchor = remap(getAnchor(), changes);
        int caret = remap(getCaretPosition(), changes);
        replaceText(start, end, updated);
        selectRange(anchor, caret);
    }

    private void insertBreak(int start, int end) {
        String source = getText();
        int lineStart = lineStart(source, start);
        int indentEnd = lineStart;
        while (indentEnd < start && (source.charAt(indentEnd) == ' ' || source.charAt(indentEnd) == '\t')) {
            indentEnd++;
        }
        String indentation = source.substring(lineStart, indentEnd);
        String before = source.substring(lineStart, start).stripTrailing();
        boolean afterObject = before.endsWith("{");
        boolean afterArray = before.endsWith("[");
        String newline = "\n" + indentation + (afterObject || afterArray ? INDENT : "");
        boolean betweenBrackets = end < source.length() && (afterObject && source.charAt(end) == '}'
                || afterArray && source.charAt(end) == ']');
        replaceText(start, end, betweenBrackets ? newline + "\n" + indentation : newline);
        positionCaret(start + newline.length());
    }

    private static int lineStart(String source, int index) {
        return source.lastIndexOf('\n', index - 1) + 1;
    }

    private static int lineEnd(String source, int index) {
        int newline = source.indexOf('\n', index);
        return newline < 0 ? source.length() : newline;
    }

    private static int indentationToRemove(String source, int start, int end) {
        if (start < end && source.charAt(start) == '\t') {
            return 1;
        }
        int spaces = 0;
        while (spaces < INDENT_WIDTH && start + spaces < end && source.charAt(start + spaces) == ' ') {
            spaces++;
        }
        return spaces;
    }

    private static int remap(int position, List<IndentEdit> changes) {
        int mapped = position;
        for (var edit : changes) {
            if (position >= edit.start()) {
                mapped += edit.inserted() - Math.min(edit.removed(), position - edit.start());
            }
        }
        return mapped;
    }

    private record IndentEdit(int start, int removed, int inserted) {}

    private static final class SyntaxSkin extends TextAreaSkin {
        private static final int MAX_LENGTH = 100_000;
        private static final int MAX_TOKENS = 8_000;
        private static final int MAX_PIXELS = 4_000_000;
        private static final int DEFAULT_ARGB = 0xff383471;
        private static final Color DEFAULT_COLOR = Color.web("#383471");
        private final ObjectProperty<Paint> syntaxFill = new SimpleObjectProperty<>(DEFAULT_COLOR);
        private final PauseTransition refresh = new PauseTransition(Duration.millis(45));

        SyntaxSkin(RequestBodyEditor editor) {
            super(editor);
            textFillProperty().bind(syntaxFill);
            refresh.setOnFinished(event -> highlight());
            registerChangeListener(editor.textProperty(), observable -> refresh.playFromStart());
            registerChangeListener(editor.fontProperty(), observable -> refresh.playFromStart());
            refresh.playFromStart();
        }

        @Override
        public void dispose() {
            refresh.stop();
            textFillProperty().unbind();
            super.dispose();
        }

        private void highlight() {
            String source = getSkinnable().getText();
            if (source.length() > MAX_LENGTH || !JsonSyntax.looksLikeJson(source)) {
                clearHighlight();
                return;
            }
            var tokens = JsonSyntax.tokens(source, MAX_TOKENS);
            if (tokens.isEmpty() || tokens.size() > MAX_TOKENS) {
                clearHighlight();
                return;
            }

            // A textura fornece as cores, enquanto o TextArea nativo desenha os glifos, o cursor e a seleção.
            Text layout = new Text(source);
            layout.setTextOrigin(VPos.TOP);
            layout.setFont(getSkinnable().getFont());
            var bounds = layout.getLayoutBounds();
            int width = (int) Math.ceil(bounds.getWidth()) + 2;
            int height = (int) Math.ceil(bounds.getHeight()) + 2;
            if ((long) width * height > MAX_PIXELS) {
                clearHighlight();
                return;
            }

            int[] pixels = new int[width * height];
            Arrays.fill(pixels, DEFAULT_ARGB);
            Path shape = new Path();
            shape.setFill(Color.BLACK);
            shape.setStroke(null);
            for (var token : tokens) {
                shape.getElements().setAll(layout.rangeShape(token.start(), token.end()));
                var range = shape.getBoundsInLocal();
                int left = Math.max(0, (int) Math.floor(range.getMinX()));
                int right = Math.min(width, (int) Math.ceil(range.getMaxX()));
                int top = Math.max(0, (int) Math.floor(range.getMinY()));
                int bottom = Math.min(height, (int) Math.ceil(range.getMaxY()));
                for (int y = top; y < bottom && left < right; y++) {
                    Arrays.fill(pixels, y * width + left, y * width + right, token.kind().argb);
                }
            }
            WritableImage colors = new WritableImage(width, height);
            colors.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
            syntaxFill.set(new ImagePattern(colors, 0, 0, width, height, false));
        }

        private void clearHighlight() {
            syntaxFill.set(DEFAULT_COLOR);
        }
    }
}

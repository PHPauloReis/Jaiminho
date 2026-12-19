package br.com.jaiminho.view;

import br.com.jaiminho.client.RequestVariables;
import javafx.geometry.Rectangle2D;
import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.control.Skin;
import javafx.scene.control.TextField;
import javafx.scene.control.skin.TextFieldSkin;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.transform.Scale;

import java.util.function.Predicate;

final class VariableUrlField extends TextField {
    private final Predicate<String> isDefined;

    VariableUrlField(String text, Predicate<String> isDefined) {
        super(text);
        this.isDefined = isDefined;
    }

    @Override
    protected Skin<?> createDefaultSkin() {
        return new VariableSkin(this);
    }

    private static final class VariableSkin extends TextFieldSkin {
        private final Group backgrounds = highlightLayer();
        private final Group styledText = highlightLayer();

        VariableSkin(VariableUrlField field) {
            super(field);
            getChildren().addFirst(backgrounds);
            getChildren().addLast(styledText);
            registerChangeListener(field.textProperty(), observable -> field.requestLayout());
            registerChangeListener(field.caretPositionProperty(), observable -> field.requestLayout());
            registerChangeListener(field.selectionProperty(), observable -> field.requestLayout());
            registerChangeListener(field.focusedProperty(), observable -> field.requestLayout());
        }

        @Override
        protected void layoutChildren(double x, double y, double width, double height) {
            super.layoutChildren(x, y, width, height);
            clipToField(backgrounds, x, width);
            clipToField(styledText, x, width);
            backgrounds.getChildren().clear();
            styledText.getChildren().clear();
            var field = (VariableUrlField) getSkinnable();
            var bold = Font.font(field.getFont().getFamily(), FontWeight.BOLD, field.getFont().getSize());
            RequestVariables.referencesInUrl(field.getText())
                    .forEach(reference -> drawPill(field, reference, y + height / 2, bold));
        }

        private void drawPill(VariableUrlField field, RequestVariables.Reference reference, double centerY, Font bold) {
            Rectangle2D first = getCharacterBounds(reference.start());
            Rectangle2D last = getCharacterBounds(reference.end() - 1);
            double left = Math.min(first.getMinX(), last.getMinX());
            double right = Math.max(first.getMaxX(), last.getMaxX());
            double height = Math.max(first.getHeight(), last.getHeight()) + 2;
            Rectangle pill = new Rectangle(left - 2, centerY - height / 2, right - left + 4, height);
            pill.setArcWidth(10);
            pill.setArcHeight(10);
            String state = field.isDefined.test(reference.name()) ? "variable-defined" : "variable-missing";
            pill.getStyleClass().addAll("url-variable-pill", state);

            // A seleção e o cursor do campo precisam ficar visíveis durante a edição da variável.
            if (containsEditingPosition(field, reference)) {
                backgrounds.getChildren().add(pill);
                return;
            }
            Text caption = new Text(left, centerY, field.getText().substring(reference.start(), reference.end()));
            caption.setTextOrigin(VPos.CENTER);
            caption.setFont(bold);
            caption.getStyleClass().addAll("url-variable-caption", state);
            double captionWidth = caption.getLayoutBounds().getWidth();
            if (captionWidth > right - left) {
                caption.getTransforms().add(new Scale((right - left) / captionWidth, 1, left, centerY));
            }
            styledText.getChildren().addAll(pill, caption);
        }

        private static boolean containsEditingPosition(TextField field, RequestVariables.Reference reference) {
            if (!field.isFocused()) {
                return false;
            }
            var selection = field.getSelection();
            return selection.getLength() == 0
                    ? field.getCaretPosition() >= reference.start() && field.getCaretPosition() <= reference.end()
                    : selection.getStart() < reference.end() && selection.getEnd() > reference.start();
        }

        private static Group highlightLayer() {
            Group layer = new Group();
            layer.setMouseTransparent(true);
            layer.setManaged(false);
            layer.setClip(new Rectangle());
            return layer;
        }

        private void clipToField(Group layer, double x, double width) {
            var clip = (Rectangle) layer.getClip();
            clip.setX(x - 3);
            clip.setWidth(width + 6);
            clip.setHeight(getSkinnable().getHeight());
        }
    }
}

package br.com.jaiminho.view;

import br.com.jaiminho.client.RequestVariables;
import br.com.jaiminho.model.Environment;
import br.com.jaiminho.repository.WorkspaceRepository;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static br.com.jaiminho.view.RequestView.*;

final class EnvironmentsView {
    private static final Environment NONE = new Environment(0, "Sem ambiente", Map.of());

    private final WorkspaceRepository repository;
    private final Runnable onChange;
    private final ComboBox<Environment> selector = new ComboBox<>();
    private Environment active;
    private boolean updating;

    EnvironmentsView(WorkspaceRepository repository, Runnable onChange) throws SQLException {
        this.repository = repository;
        this.onChange = onChange;
        var stored = repository.environments();
        selector.getItems().add(NONE);
        selector.getItems().addAll(stored.items());
        active = stored.items().stream().filter(item -> item.id() == stored.activeId()).findFirst().orElse(NONE);
        selector.setValue(active);
    }

    HBox build() {
        selector.setPrefWidth(165);
        selector.setAccessibleText("Ambiente ativo");
        selector.valueProperty().addListener((observable, previous, selected) -> {
            if (!updating && selected != null) {
                select(selected);
            }
        });
        MenuItem create = new MenuItem("Novo ambiente");
        create.setOnAction(event -> edit(NONE));
        MenuItem edit = new MenuItem("Editar ambiente ativo");
        edit.disableProperty().bind(selector.valueProperty().isEqualTo(NONE));
        edit.setOnAction(event -> edit(active));
        MenuButton manage = new MenuButton("Ambientes", null, create, edit);
        return row(6, selector, manage);
    }

    Map<String, String> variables() {
        return active.variables();
    }

    private void select(Environment selected) {
        try {
            repository.selectEnvironment(selected.id());
            active = selected;
            onChange.run();
        } catch (SQLException exception) {
            setSelected(active);
            Alert error = new Alert(Alert.AlertType.ERROR, "Não foi possível selecionar o ambiente no SQLite.");
            error.initOwner(selector.getScene().getWindow());
            error.showAndWait();
        }
    }

    private void setSelected(Environment environment) {
        updating = true;
        selector.setValue(environment);
        updating = false;
    }

    private void edit(Environment environment) {
        boolean creating = environment.id() == 0;
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle(creating ? "Novo ambiente" : "Editar ambiente");
        dialog.initOwner(selector.getScene().getWindow());

        TextField name = new TextField(creating ? "" : environment.name());
        name.setAccessibleText("Nome do ambiente");
        name.setPromptText("Nome do ambiente");

        List<VariableRow> variables = new ArrayList<>();
        VBox rows = new VBox(6);
        environment.variables().forEach((key, value) -> addRow(rows, variables, key, value));
        if (variables.isEmpty()) {
            addRow(rows, variables, "", "");
        }
        ScrollPane scroll = new ScrollPane(rows);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(205);
        rows.setPadding(new Insets(6));
        Button add = button("+ Variável", "secondary-button");
        add.setOnAction(event -> addRow(rows, variables, "", "").requestFocus());
        Label feedback = label("", "environment-error");
        feedback.setWrapText(true);
        VBox fields = new VBox(10, new Label("Nome do ambiente"), name,
                label("Variáveis", "section-title"), scroll, add, feedback);
        fields.setPrefWidth(520);

        var save = new ButtonType("Salvar", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().setContent(fields);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        dialog.getDialogPane().lookupButton(save).addEventFilter(ActionEvent.ACTION, event -> {
            try {
                if (name.getText().isBlank()) {
                    throw new IllegalArgumentException("Informe um nome para o ambiente.");
                }
                Environment saved = repository.saveEnvironment(environment.id(), name.getText(), readVariables(variables));
                updating = true;
                selector.getItems().removeIf(item -> item.id() == saved.id());
                selector.getItems().add(saved);
                updating = false;
                setSelected(saved);
                select(saved);
            } catch (IllegalArgumentException error) {
                feedback.setText(error.getMessage());
                event.consume();
            } catch (SQLException error) {
                feedback.setText("Não foi possível salvar o ambiente no SQLite.");
                event.consume();
            }
        });
        dialog.showAndWait();
    }

    private static TextField addRow(VBox rows, List<VariableRow> variables, String key, String value) {
        TextField name = new TextField(key);
        name.setPromptText("Variável");
        name.setAccessibleText("Nome da variável");
        TextField field = new TextField(value);
        field.setPromptText("Valor");
        field.setAccessibleText("Valor da variável");
        HBox.setHgrow(field, Priority.ALWAYS);
        var variable = new VariableRow(name, field);
        Button remove = button("×", "secondary-button");
        remove.setAccessibleText("Remover variável");
        HBox row = row(6, name, field, remove);
        remove.setOnAction(event -> {
            variables.remove(variable);
            rows.getChildren().remove(row);
        });
        variables.add(variable);
        rows.getChildren().add(row);
        return name;
    }

    private static Map<String, String> readVariables(List<VariableRow> rows) {
        Map<String, String> values = new LinkedHashMap<>();
        for (VariableRow row : rows) {
            String key = row.name().getText().strip();
            String value = row.value().getText();
            if (key.isEmpty() && value.isEmpty()) {
                continue;
            }
            if (!RequestVariables.validName(key)) {
                throw new IllegalArgumentException("Use letras de A a Z, números, ponto, hífen ou sublinhado no nome da variável.");
            }
            if (values.putIfAbsent(key, value) != null) {
                throw new IllegalArgumentException("A variável “" + key + "” aparece mais de uma vez.");
            }
        }
        return values;
    }

    private record VariableRow(TextField name, TextField value) {}
}

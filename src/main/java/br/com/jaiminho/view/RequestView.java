package br.com.jaiminho.view;

import br.com.jaiminho.client.RequestClient;
import br.com.jaiminho.model.RequestDraft;
import br.com.jaiminho.repository.WorkspaceRepository;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.scene.shape.FillRule;
import javafx.scene.shape.SVGPath;

import java.net.ConnectException;
import java.net.http.HttpTimeoutException;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletionException;

public final class RequestView {
    private static final String[] METHODS = {"GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS"};

    private final VBox requestArea = new VBox();
    private RequestDraft newRequest = new RequestDraft("Nova requisição", "GET", "");
    private final CollectionsView collections;
    private final EnvironmentsView environments;
    private final RequestClient client = new RequestClient();
    private final ResponseView response = new ResponseView();
    private final CurlView curl = new CurlView();
    private final BorderPane workspaceArea = new BorderPane();
    private final Label footer = label("", "muted");
    private RequestDraft active = newRequest;
    private CollectionsView.OpenedResponse savedResponse;
    private Label breadcrumbContext;
    private Label breadcrumbName;
    private Label requestTitle;
    private VariableUrlField urlField;

    public RequestView(WorkspaceRepository repository) throws SQLException {
        collections = new CollectionsView(repository, repository.catalog(), this::open, this::openSavedResponse,
                this::responseDeleted, this::catalogChanged);
        environments = new EnvironmentsView(repository, this::environmentChanged);
    }

    public BorderPane build() {
        BorderPane root = new BorderPane();
        root.setTop(topBar());
        VBox sidebar = collections.build();
        workspaceArea.setCenter(workspace());
        workspaceArea.setMinWidth(620);
        SplitPane layout = new SplitPane(sidebar, workspaceArea);
        layout.getStyleClass().add("sidebar-split");
        layout.setDividerPositions(0.19);
        SplitPane.setResizableWithParent(sidebar, false);
        root.setCenter(layout);
        HBox status = row(8, label("●", "online"), footer, spacer(), label("Jaiminho 0.1", "muted"));
        status.getStyleClass().add("status-bar");
        root.setBottom(status);
        root.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (!event.isShortcutDown() || event.isShiftDown() || event.isAltDown()) {
                return;
            }
            Runnable action = switch (event.getCode()) {
                case N -> this::createRequest;
                case S -> this::saveRequest;
                case ENTER -> this::sendRequest;
                default -> null;
            };
            if (action != null) {
                event.consume();
                action.run();
            }
        });
        open(active);
        return root;
    }

    private HBox topBar() {
        SVGPath icon = new SVGPath();
        icon.setContent("""
                M 1 4.1 H 2.2 C 3.2 2.1 5.1 1 7.3 1 C 9.6 1 11.1 2 12.2 3.4
                Q 13.5 2.7 14.8 3.4 C 15.9 2 17.4 1 19.7 1 C 21.9 1 23.8 2.1 24.8 4.1
                H 26 A 0.9 0.9 0 0 1 26 5.9 H 25.3 C 25.1 8.6 22.7 10.6 19.7 10.6
                C 16.5 10.6 14.4 8.6 14.1 6 Q 13.5 5.2 12.9 6 C 12.6 8.6 10.5 10.6 7.3 10.6
                C 4.3 10.6 1.9 8.6 1.7 5.9 H 1 A 0.9 0.9 0 0 1 1 4.1 Z
                M 7.3 2.6 C 5 2.6 3.3 4 3.3 5.8 C 3.3 7.6 5 9 7.3 9
                C 9.6 9 11.4 7.6 11.4 5.8 C 11.4 4 9.6 2.6 7.3 2.6 Z
                M 19.7 2.6 C 17.4 2.6 15.6 4 15.6 5.8 C 15.6 7.6 17.4 9 19.7 9
                C 22 9 23.7 7.6 23.7 5.8 C 23.7 4 22 2.6 19.7 2.6 Z
                M 13.5 12 Q 11 9.7 8.6 11.1 C 6.7 12.2 6.4 14.4 2.8 15.5
                C 3 17.3 5 18.2 6.5 17.6 Q 7.8 18.6 9.3 17.5 Q 11.3 18.4 13.5 15.9
                Q 15.7 18.4 17.7 17.5 Q 19.2 18.6 20.5 17.6 C 22 18.2 24 17.3 24.2 15.5
                C 20.6 14.4 20.3 12.2 18.4 11.1 Q 16 9.7 13.5 12 Z
                """);
        icon.setFillRule(FillRule.EVEN_ODD);
        icon.getStyleClass().add("brand-icon");
        StackPane mark = new StackPane(icon);
        mark.getStyleClass().add("brand-mark");

        Button create = button("+  Nova", "secondary-button");
        create.setOnAction(event -> createRequest());
        create.setTooltip(new Tooltip("Nova requisição · Ctrl+N"));
        Button save = button("Salvar", "secondary-button");
        save.setOnAction(event -> saveRequest());
        save.setTooltip(new Tooltip("Salvar requisição · Ctrl+S"));
        ToggleButton code = new ToggleButton("cURL");
        code.getStyleClass().add("curl-toggle");
        code.setOnAction(event -> {
            workspaceArea.setRight(code.isSelected() ? curl : null);
            refreshCurl();
        });
        HBox bar = row(12, mark, label("Jaiminho", "brand"), label("/", "subtle"),
                label("Workspace local", "muted"), spacer(), create, save, environments.build(), code);
        bar.getStyleClass().add("top-bar");
        return bar;
    }

    private VBox workspace() {
        SplitPane split = new SplitPane(requestArea, response.build(this::saveResponse));
        split.setOrientation(javafx.geometry.Orientation.VERTICAL);
        split.setDividerPositions(0.55);
        split.getStyleClass().add("workspace-split");
        VBox.setVgrow(split, Priority.ALWAYS);
        return new VBox(split);
    }

    private void open(RequestDraft draft) {
        savedResponse = null;
        collections.focus(draft);
        displayRequest(draft);
    }

    private void openSavedResponse(CollectionsView.OpenedResponse saved) {
        savedResponse = saved;
        displayRequest(saved.draft());
    }

    private void responseDeleted(long id) {
        if (savedResponse != null && savedResponse.summary().id() == id) {
            open(active);
            footer.setText("Resposta salva excluída");
        }
    }

    private void displayRequest(RequestDraft draft) {
        active = draft;

        breadcrumbContext = label(collections.context(draft), "muted");
        breadcrumbName = label(draft.name(), "breadcrumb-current");
        HBox breadcrumb = row(8, breadcrumbContext, label("›", "subtle"), breadcrumbName);
        breadcrumb.getStyleClass().add("breadcrumb");
        requestTitle = label(draft.name(), "request-title");
        ComboBox<String> method = new ComboBox<>();
        method.getItems().addAll(METHODS);
        method.setValue(draft.method());
        method.setAccessibleText("Método HTTP");
        method.getStyleClass().addAll("method-picker", methodStyle(draft.method()));
        method.valueProperty().addListener((observable, oldValue, newValue) -> {
            draft.setMethod(newValue);
            method.getStyleClass().remove(methodStyle(oldValue));
            method.getStyleClass().add(methodStyle(newValue));
            refreshCurl();
        });

        VariableUrlField url = new VariableUrlField(draft.url(), name -> environments.variables().containsKey(name));
        urlField = url;
        url.setPromptText("Digite a URL da requisição");
        url.setAccessibleText("URL da requisição");
        HBox.setHgrow(url, Priority.ALWAYS);
        HBox address = row(0, method, url);
        address.getStyleClass().add("address");
        HBox.setHgrow(address, Priority.ALWAYS);

        Button send = button("Enviar  →", "primary-button");
        send.setTooltip(new Tooltip("Enviar requisição · Ctrl+Enter"));
        send.disableProperty().bind(draft.sendingProperty().or(
                Bindings.createBooleanBinding(() -> url.getText().isBlank(), url.textProperty())));
        send.textProperty().bind(Bindings.when(draft.sendingProperty()).then("Enviando…").otherwise("Enviar  →"));
        send.setOnAction(event -> sendRequest());
        url.setOnAction(event -> send.fire());
        HBox requestLine = row(10, address, send);
        TabPane tabs = tabs(
                tab("Parâmetros", parameters(draft, url)),
                tab("Autorização", authorization(draft)),
                tab("Cabeçalhos", fields("Cabeçalhos da requisição", draft.headers(), new GridPane(), this::refreshCurl)),
                tab("Corpo", body(draft)));
        VBox.setVgrow(tabs, Priority.ALWAYS);
        VBox editor = new VBox(12, requestTitle, requestLine, tabs);
        editor.getStyleClass().add("editor");
        VBox.setVgrow(editor, Priority.ALWAYS);
        requestArea.getChildren().setAll(breadcrumb, editor);
        updateResponse();
        refreshCurl();
    }

    private void environmentChanged() {
        if (urlField != null) {
            urlField.requestLayout();
        }
        refreshCurl();
    }

    private void refreshCurl() {
        if (workspaceArea.getRight() == curl) {
            curl.refresh(() -> client.prepare(active, environments.variables()));
        }
    }

    private void catalogChanged(Set<Long> deletedRequests) {
        if (active.saved() != null && deletedRequests.contains(active.saved().id())) {
            open(newRequest);
            footer.setText("Requisição excluída");
        } else {
            breadcrumbContext.setText(collections.context(active));
            breadcrumbName.setText(active.name());
            requestTitle.setText(active.name());
        }
    }

    private void createRequest() {
        RequestDraft draft = newRequest;
        boolean hasChanges = !draft.url().isBlank() || !"GET".equals(draft.method()) || !draft.body().isEmpty()
                || !draft.parameters().isEmpty() || !draft.headers().isEmpty()
                || !RequestDraft.NO_AUTH.equals(draft.authType()) || !draft.token().isEmpty()
                || draft.sendingProperty().get() || draft.result() != null;
        if (hasChanges) {
            var cancel = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
            var discard = new ButtonType("Descartar e criar", ButtonBar.ButtonData.OTHER);
            var confirm = new Alert(Alert.AlertType.CONFIRMATION,
                    "A nova requisição substituirá o rascunho atual.", cancel, discard);
            confirm.initOwner(requestArea.getScene().getWindow());
            confirm.setTitle("Nova requisição");
            confirm.setHeaderText("Descartar o rascunho?");
            ((Button) confirm.getDialogPane().lookupButton(cancel)).setDefaultButton(true);
            if (confirm.showAndWait().orElse(cancel) != discard) {
                return;
            }
        }
        newRequest = new RequestDraft("Nova requisição", "GET", "");
        open(newRequest);
        urlField.requestFocus();
    }

    private void saveRequest() {
        RequestDraft draft = active;
        if (collections.save(draft)) {
            if (draft == newRequest) {
                newRequest = new RequestDraft("Nova requisição", "GET", "");
            }
            open(draft);
            footer.setText("Requisição salva");
        }
    }

    private void sendRequest() {
        RequestDraft draft = active;
        if (draft.sendingProperty().get()) {
            return;
        }
        if (savedResponse != null) {
            savedResponse = null;
            collections.focus(draft);
        }
        draft.setOutcome(null, null);
        try {
            var request = client.send(client.prepare(draft, environments.variables()));
            draft.sendingProperty().set(true);
            request.whenComplete((result, error) -> Platform.runLater(() -> {
                draft.setOutcome(result, error == null ? null : requestError(error));
                draft.sendingProperty().set(false);
                if (draft == active) {
                    updateResponse();
                }
            }));
        } catch (IllegalArgumentException exception) {
            draft.setOutcome(null, exception.getMessage());
        }
        updateResponse();
    }

    private void updateResponse() {
        if (savedResponse != null) {
            response.showSaved(savedResponse.summary().name(), savedResponse.result());
            footer.setText("Resposta salva · HTTP " + savedResponse.result().statusCode());
            return;
        }
        response.show(active);
        if (active.sendingProperty().get()) {
            footer.setText("Enviando requisição…");
        } else if (active.error() != null) {
            footer.setText("Falha no envio");
        } else if (active.result() != null) {
            footer.setText("Resposta HTTP " + active.result().statusCode());
        } else {
            footer.setText("Pronto para enviar");
        }
    }

    private void saveResponse() {
        if (savedResponse == null && collections.saveResponse(active)) {
            footer.setText("Resposta salva");
        }
    }

    private static String requestError(Throwable error) {
        Throwable cause = error instanceof CompletionException ? error.getCause() : error;
        if (cause instanceof HttpTimeoutException) {
            return "O tempo de espera pela resposta expirou.";
        }
        if (cause instanceof ConnectException) {
            return "Não foi possível conectar ao servidor. Confira o endereço e a porta.";
        }
        return "Não foi possível receber a resposta (" + cause.getClass().getSimpleName() + ").";
    }

    private VBox parameters(RequestDraft draft, TextField url) {
        GridPane grid = new GridPane();
        Runnable updateUrl = () -> {
            draft.setUrl(QueryParameters.updateUrl(draft.url(), draft.parameters()));
            url.setText(draft.url());
        };
        VBox panel = fields("Parâmetros da URL", draft.parameters(), grid, updateUrl);
        url.textProperty().addListener((observable, previous, current) -> {
            String previousQuery = QueryParameters.queryOf(draft.url());
            String currentQuery = QueryParameters.queryOf(current);
            draft.setUrl(current);
            if (!previousQuery.equals(currentQuery)) {
                draft.parameters().setAll(QueryParameters.read(currentQuery, draft.parameters()));
                refreshFields(grid, draft.parameters(), updateUrl);
            }
            refreshCurl();
        });
        return panel;
    }

    private VBox fields(String title, ObservableList<RequestDraft.Field> fields, GridPane grid, Runnable onEdit) {
        grid.getStyleClass().add("field-grid");
        grid.getColumnConstraints().add(new ColumnConstraints(39));
        for (int width : new int[]{28, 28, 44}) {
            ColumnConstraints column = new ColumnConstraints();
            column.setHgrow(Priority.ALWAYS);
            column.setPrefWidth(width * 5.0);
            grid.getColumnConstraints().add(column);
        }
        grid.getColumnConstraints().add(new ColumnConstraints(38));
        refreshFields(grid, fields, onEdit);

        Button add = button("+  Adicionar", "text-button");
        add.setOnAction(event -> {
            fields.add(new RequestDraft.Field(true, "", "", ""));
            TextField key = appendField(grid, fields, fields.size() - 1, onEdit);
            key.requestFocus();
        });
        HBox header = row(8, label(title, "section-title"), spacer(), add);
        ScrollPane scroll = new ScrollPane(grid);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("field-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        return panel(header, scroll);
    }

    private void refreshFields(GridPane grid, ObservableList<RequestDraft.Field> fields, Runnable onEdit) {
        grid.getChildren().clear();
        grid.addRow(0, heading(""), heading("Chave"), heading("Valor"), heading("Descrição"), heading(""));
        for (int index = 0; index < fields.size(); index++) {
            appendField(grid, fields, index, onEdit);
        }
    }

    private TextField appendField(GridPane grid, ObservableList<RequestDraft.Field> fields, int index, Runnable onEdit) {
        RequestDraft.Field field = fields.get(index);
        CheckBox enabled = new CheckBox();
        enabled.setSelected(field.enabled());
        enabled.setAccessibleText("Ativar linha " + (index + 1));
        StackPane check = new StackPane(enabled);
        check.getStyleClass().add("grid-cell");
        TextField key = cell(field.key(), "Chave");
        TextField value = cell(field.value(), "Valor");
        TextField description = cell(field.description(), "Descrição");
        Runnable save = () -> fields.set(index,
                new RequestDraft.Field(enabled.isSelected(), key.getText(), value.getText(), description.getText()));
        Runnable update = () -> {
            save.run();
            onEdit.run();
        };
        enabled.selectedProperty().addListener((observable, previous, current) -> update.run());
        key.textProperty().addListener((observable, previous, current) -> update.run());
        value.textProperty().addListener((observable, previous, current) -> update.run());
        description.textProperty().addListener((observable, previous, current) -> save.run());
        Button remove = button("×", "remove-button");
        remove.setAccessibleText("Remover linha " + (index + 1));
        remove.setMaxWidth(Double.MAX_VALUE);
        remove.setOnAction(event -> {
            fields.remove(index);
            refreshFields(grid, fields, onEdit);
            onEdit.run();
        });
        grid.addRow(index + 1, check, key, value, description, remove);
        return key;
    }

    private VBox authorization(RequestDraft draft) {
        ComboBox<String> type = new ComboBox<>();
        type.getItems().addAll(RequestDraft.NO_AUTH, RequestDraft.BEARER_AUTH);
        type.setValue(draft.authType());
        type.setAccessibleText("Tipo de autenticação");

        PasswordField token = new PasswordField();
        token.setText(draft.token());
        token.setPromptText("Token");
        token.setAccessibleText("Bearer Token");
        token.setMaxWidth(420);
        token.visibleProperty().bind(type.valueProperty().isEqualTo(RequestDraft.BEARER_AUTH));
        token.managedProperty().bind(token.visibleProperty());
        token.textProperty().addListener(observable -> {
            draft.setToken(token.getText());
            refreshCurl();
        });
        type.valueProperty().addListener(observable -> {
            draft.setAuthType(type.getValue());
            refreshCurl();
        });
        return panel(label("Tipo de autenticação", "section-title"), type, token);
    }

    private VBox body(RequestDraft draft) {
        var text = new RequestBodyEditor(draft.body());
        text.textProperty().addListener(observable -> {
            draft.setBody(text.getText());
            refreshCurl();
        });
        VBox.setVgrow(text, Priority.ALWAYS);
        return panel(label("Corpo da requisição", "section-title"), text);
    }

    private static TextField cell(String value, String hint) {
        TextField input = new TextField(value);
        input.setPromptText(hint);
        input.setAccessibleText(hint);
        input.getStyleClass().add("grid-cell");
        return input;
    }

    private static Label heading(String text) {
        Label heading = label(text, "grid-heading");
        heading.setMaxWidth(Double.MAX_VALUE);
        return heading;
    }

    static String methodStyle(String method) {
        return "method-" + method.toLowerCase(Locale.ROOT);
    }

    static TabPane tabs(Tab... items) {
        TabPane pane = new TabPane(items);
        pane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        return pane;
    }

    static Tab tab(String title, Node content) {
        return new Tab(title, content);
    }

    static VBox panel(Node... children) {
        VBox panel = new VBox(9, children);
        panel.setPadding(new Insets(12, 0, 0, 0));
        return panel;
    }

    static HBox row(double gap, Node... children) {
        HBox row = new HBox(gap, children);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    static Region spacer() {
        Region region = new Region();
        HBox.setHgrow(region, Priority.ALWAYS);
        return region;
    }

    static Label label(String value, String... classes) {
        Label label = new Label(value);
        label.getStyleClass().addAll(classes);
        return label;
    }

    static Button button(String value, String style) {
        Button button = new Button(value);
        button.getStyleClass().add(style);
        return button;
    }
}

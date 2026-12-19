package br.com.jaiminho.view;

import br.com.jaiminho.model.RequestDraft;
import br.com.jaiminho.model.WorkspaceCatalog;
import br.com.jaiminho.repository.WorkspaceRepository;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.scene.control.*;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static br.com.jaiminho.model.WorkspaceCatalog.*;
import static br.com.jaiminho.repository.WorkspaceRepository.*;
import static br.com.jaiminho.view.RequestView.*;

final class CollectionsView {
    private final WorkspaceRepository repository;
    private final WorkspaceCatalog catalog;
    private final List<RequestDraft> samples;
    private final Consumer<RequestDraft> open;
    private final Consumer<Set<Long>> catalogChanged;
    private final TreeView<Entry> tree = new TreeView<>();
    private final TextField filter = new TextField();
    private final List<Target> destinations = new ArrayList<>();
    private final Map<Long, RequestDraft> loaded = new HashMap<>();
    private Location lastLocation;
    private boolean updatingTree;

    CollectionsView(WorkspaceRepository repository, WorkspaceCatalog catalog, List<RequestDraft> samples,
                    Consumer<RequestDraft> open, Consumer<Set<Long>> catalogChanged) {
        this.repository = repository;
        this.catalog = catalog;
        this.samples = samples;
        this.open = open;
        this.catalogChanged = catalogChanged;
    }

    VBox build() {
        Button addCollection = button("+ Coleção", "secondary-button");
        Button addFolder = button("+ Pasta", "secondary-button");
        addCollection.setOnAction(event -> createCollection());
        addFolder.setOnAction(event -> createFolder());
        filter.setPromptText("Filtrar coleções e requisições");
        filter.setAccessibleText("Filtrar coleções e requisições");
        filter.textProperty().addListener(observable -> refresh());

        tree.setShowRoot(false);
        tree.setAccessibleText("Coleções e requisições");
        tree.getStyleClass().add("collections-tree");
        tree.setCellFactory(ignored -> new TreeCell<>() {
            @Override
            protected void updateItem(Entry entry, boolean empty) {
                super.updateItem(entry, empty);
                setText(null);
                setGraphic(null);
                setTooltip(null);
                setContextMenu(null);
                setAccessibleText(null);
                if (!empty && entry != null) {
                    Item item = entry.item();
                    Label name = new Label(entry.name());
                    if (item != null) {
                        setContextMenu(itemActions(item));
                        name.addEventFilter(MouseEvent.MOUSE_PRESSED, CollectionsView::consumeDoubleClick);
                        name.addEventFilter(MouseEvent.MOUSE_RELEASED, CollectionsView::consumeDoubleClick);
                        name.setOnMouseClicked(event -> {
                            if (isDoubleClick(event)) {
                                event.consume();
                                rename(item);
                            }
                        });
                    }
                    setTooltip(new Tooltip(entry.name()));
                    setAccessibleText(entry.name());
                    if (entry.method() == null) {
                        setGraphic(name);
                    } else {
                        setGraphic(row(5, label(entry.method(), "method-tag", methodStyle(entry.method())), name));
                    }
                }
            }
        });
        tree.getSelectionModel().selectedItemProperty().addListener((observable, previous, current) -> {
            if (!updatingTree && current != null) {
                if (current.getValue().location() != null) {
                    lastLocation = current.getValue().location();
                }
                openEntry(current.getValue());
            }
        });
        refresh();

        VBox.setVgrow(tree, Priority.ALWAYS);
        VBox sidebar = new VBox(12, label("Coleções", "sidebar-title"), row(6, addCollection, addFolder), filter, tree);
        sidebar.getStyleClass().add("sidebar");
        return sidebar;
    }

    private static boolean isDoubleClick(MouseEvent event) {
        return event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2;
    }

    private static void consumeDoubleClick(MouseEvent event) {
        if (isDoubleClick(event)) {
            event.consume();
        }
    }

    boolean save(RequestDraft draft) {
        if (!ensureCollection()) {
            return false;
        }
        Location preferred = draft.saved() == null ? selectedLocation() : draft.saved().location();
        String initialName = draft.name().equals("Nova requisição") && draft.saved() == null ? "" : draft.name();
        Optional<NamedDestination> input = destinationDialog("Salvar requisição", "Salvar", initialName, preferred);
        if (input.isEmpty()) {
            return false;
        }
        try {
            NamedDestination destination = input.get();
            RequestSummary saved = repository.save(draft, destination.name(), destination.location());
            draft.markSaved(saved);
            catalog.requests().removeIf(request -> request.id() == saved.id());
            catalog.requests().add(saved);
            loaded.put(saved.id(), draft);
            refresh();
            return true;
        } catch (SQLException error) {
            showError("Não foi possível salvar a requisição no SQLite.");
            return false;
        }
    }

    String context(RequestDraft draft) {
        if (samples.contains(draft)) {
            return "API de exemplo";
        }
        if (draft.saved() != null) {
            return destinations.stream().filter(target -> target.location().equals(draft.saved().location()))
                    .map(Target::path).findFirst().orElse("Coleções");
        }
        return "Rascunhos";
    }

    void focus(RequestDraft draft) {
        TreeItem<Entry> item = null;
        if (draft.saved() != null || samples.contains(draft)) {
            item = find(tree.getRoot(), entry -> entry.sample() == draft || draft.saved() != null
                    && Objects.equals(entry.requestId(), draft.saved().id()));
        }
        select(item);
    }

    void refresh() {
        Entry selected = selectedEntry();
        var root = new TreeItem<Entry>();
        root.setExpanded(true);
        Map<Location, TreeItem<Entry>> branches = new HashMap<>();
        for (Collection collection : catalog.collections()) {
            var location = new Location(collection.id(), null);
            var branch = node(new Entry(collection.name(), null, location, null, null));
            branches.put(location, branch);
            root.getChildren().add(branch);
        }
        for (Folder folder : catalog.folders()) {
            var location = new Location(folder.parent().collectionId(), folder.id());
            branches.put(location, node(new Entry(folder.name(), null, location, null, null)));
        }
        for (Folder folder : catalog.folders()) {
            var location = new Location(folder.parent().collectionId(), folder.id());
            branches.get(folder.parent()).getChildren().add(branches.get(location));
        }
        destinations.clear();
        for (var collection : root.getChildren()) {
            addDestinations(collection, collection.getValue().name());
        }
        for (RequestSummary request : catalog.requests()) {
            branches.get(request.location()).getChildren().add(node(new Entry(
                    request.name(), request.method(), request.location(), request.id(), null)));
        }
        var examples = node(new Entry("API de exemplo", null, null, null, null));
        for (RequestDraft sample : samples) {
            examples.getChildren().add(node(new Entry(sample.name(), sample.method(), null, null, sample)));
        }
        root.getChildren().add(examples);

        String query = filter.getText().strip().toLowerCase(Locale.ROOT);
        if (!query.isEmpty()) {
            root.getChildren().removeIf(branch -> !matches(branch, query));
        }
        updatingTree = true;
        tree.setRoot(root);
        if (selected != null) {
            Item item = selected.item();
            tree.getSelectionModel().select(find(root, entry -> item == null ? entry.equals(selected) : item.equals(entry.item())));
        }
        updatingTree = false;
    }

    private Optional<Collection> createCollection() {
        Optional<String> name = askName("Nova coleção", "Nome da coleção", "");
        if (name.isEmpty()) {
            return Optional.empty();
        }
        try {
            Collection collection = repository.createCollection(name.get());
            catalog.collections().add(collection);
            filter.clear();
            refresh();
            select(find(tree.getRoot(), entry -> new Location(collection.id(), null).equals(entry.location())));
            return Optional.of(collection);
        } catch (SQLException error) {
            showError("Não foi possível criar a coleção no SQLite.");
            return Optional.empty();
        }
    }

    private ContextMenu itemActions(Item item) {
        MenuItem rename = new MenuItem("Renomear");
        rename.setOnAction(event -> rename(item));
        MenuItem delete = new MenuItem("Excluir");
        delete.setOnAction(event -> delete(item));
        return new ContextMenu(rename, delete);
    }

    private void rename(Item item) {
        var node = find(tree.getRoot(), entry -> item.equals(entry.item()));
        if (node == null) {
            return;
        }
        Optional<String> input = askName("Renomear " + kindName(item.kind()), "Nome", node.getValue().name());
        if (input.isEmpty()) {
            return;
        }
        try {
            String name = repository.rename(item, input.get());
            switch (item.kind()) {
                case COLLECTION -> catalog.collections().replaceAll(collection -> collection.id() == item.id()
                        ? new Collection(collection.id(), name) : collection);
                case FOLDER -> catalog.folders().replaceAll(folder -> folder.id() == item.id()
                        ? new Folder(folder.id(), folder.parent(), name) : folder);
                case REQUEST -> renameRequestInCatalog(item.id(), name);
            }
            refresh();
            catalogChanged.accept(Set.of());
        } catch (SQLException error) {
            showError("Não foi possível renomear o item no SQLite.");
        }
    }

    private void renameRequestInCatalog(long id, String name) {
        catalog.requests().replaceAll(request -> request.id() == id
                ? new RequestSummary(id, request.location(), name, request.method()) : request);
        RequestDraft draft = loaded.get(id);
        if (draft != null) {
            var saved = draft.saved();
            draft.markSaved(new RequestSummary(id, saved.location(), name, saved.method()));
        }
    }

    private void delete(Item item) {
        try {
            Deletion plan = repository.planDeletion(item);
            if (!confirmDeletion(plan)) {
                return;
            }
            repository.delete(plan);
            if (item.kind() == Kind.COLLECTION) {
                catalog.collections().removeIf(collection -> collection.id() == item.id());
            }
            catalog.folders().removeIf(folder -> plan.folders().contains(folder.id()));
            catalog.requests().removeIf(request -> plan.requests().contains(request.id()));
            plan.requests().forEach(loaded::remove);
            if (lastLocation != null && (item.kind() == Kind.COLLECTION && lastLocation.collectionId() == item.id()
                    || lastLocation.folderId() != null && plan.folders().contains(lastLocation.folderId()))) {
                lastLocation = null;
            }
            refresh();
            catalogChanged.accept(plan.requests());
        } catch (SQLException error) {
            showError("Não foi possível excluir o item no SQLite. O conteúdo pode ter mudado. Tente novamente.");
        }
    }

    private Optional<String> askName(String title, String label, String initial) {
        var dialog = new TextInputDialog(initial);
        dialog.initOwner(tree.getScene().getWindow());
        dialog.setTitle(title);
        dialog.setHeaderText(null);
        dialog.setContentText(label);
        dialog.getDialogPane().lookupButton(ButtonType.OK).disableProperty().bind(blank(dialog.getEditor()));
        return dialog.showAndWait();
    }

    private boolean confirmDeletion(Deletion plan) {
        var cancel = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        var remove = new ButtonType("Excluir", ButtonBar.ButtonData.OTHER);
        String detail = "Esta ação é permanente.";
        if (plan.item().kind() != Kind.REQUEST) {
            int folders = plan.folders().size() - (plan.item().kind() == Kind.FOLDER ? 1 : 0);
            int requests = plan.requests().size();
            detail = String.format("A exclusão inclui %d %s e %d %s.", folders, folders == 1 ? "pasta" : "pastas",
                    requests, requests == 1 ? "requisição" : "requisições");
        }
        var alert = new Alert(Alert.AlertType.CONFIRMATION, detail, cancel, remove);
        alert.initOwner(tree.getScene().getWindow());
        alert.setTitle("Confirmar exclusão");
        alert.setHeaderText("Excluir " + kindName(plan.item().kind()) + " “" + plan.name() + "”?");
        ((Button) alert.getDialogPane().lookupButton(cancel)).setDefaultButton(true);
        return alert.showAndWait().orElse(cancel) == remove;
    }

    private static String kindName(Kind kind) {
        return switch (kind) {
            case COLLECTION -> "coleção";
            case FOLDER -> "pasta";
            case REQUEST -> "requisição";
        };
    }

    private void createFolder() {
        if (!ensureCollection()) {
            return;
        }
        destinationDialog("Nova pasta", "Criar", "", selectedLocation()).ifPresent(input -> {
            try {
                Folder folder = repository.createFolder(input.name(), input.location());
                catalog.folders().add(folder);
                filter.clear();
                refresh();
                var location = new Location(folder.parent().collectionId(), folder.id());
                select(find(tree.getRoot(), entry -> location.equals(entry.location()) && entry.method() == null));
            } catch (SQLException error) {
                showError("Não foi possível criar a pasta no SQLite.");
            }
        });
    }

    private Optional<NamedDestination> destinationDialog(String title, String action, String initialName, Location preferred) {
        Dialog<NamedDestination> dialog = new Dialog<>();
        dialog.initOwner(tree.getScene().getWindow());
        dialog.setTitle(title);
        TextField name = new TextField(initialName);
        name.setAccessibleText("Nome");
        ComboBox<Target> destination = new ComboBox<>();
        destination.getItems().setAll(destinations);
        destination.setValue(destinations.stream().filter(target -> target.location().equals(preferred))
                .findFirst().orElse(destinations.getFirst()));
        destination.setAccessibleText("Destino");
        destination.setMaxWidth(Double.MAX_VALUE);
        GridPane fields = new GridPane();
        fields.setHgap(12);
        fields.setVgap(12);
        fields.setPrefWidth(400);
        fields.addRow(0, new Label("Nome"), name);
        fields.addRow(1, new Label("Destino"), destination);
        GridPane.setHgrow(name, Priority.ALWAYS);
        GridPane.setHgrow(destination, Priority.ALWAYS);
        var confirm = new ButtonType(action, ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().setContent(fields);
        dialog.getDialogPane().getButtonTypes().addAll(confirm, ButtonType.CANCEL);
        dialog.getDialogPane().lookupButton(confirm).disableProperty().bind(blank(name));
        dialog.setOnShown(event -> name.requestFocus());
        dialog.setResultConverter(button -> button == confirm
                ? new NamedDestination(name.getText(), destination.getValue().location()) : null);
        return dialog.showAndWait();
    }

    private void openEntry(Entry entry) {
        if (entry.sample() != null) {
            open.accept(entry.sample());
        } else if (entry.requestId() != null) {
            try {
                RequestDraft draft = loaded.get(entry.requestId());
                if (draft == null) {
                    draft = repository.load(entry.requestId());
                    loaded.put(entry.requestId(), draft);
                }
                open.accept(draft);
            } catch (SQLException error) {
                showError("Não foi possível abrir a requisição do SQLite.");
            }
        }
    }

    private boolean ensureCollection() {
        return !catalog.collections().isEmpty() || createCollection().isPresent();
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message);
        alert.initOwner(tree.getScene().getWindow());
        alert.setHeaderText(null);
        alert.showAndWait();
    }

    private void addDestinations(TreeItem<Entry> item, String path) {
        destinations.add(new Target(item.getValue().location(), path));
        for (var child : item.getChildren()) {
            addDestinations(child, path + " / " + child.getValue().name());
        }
    }

    private Location selectedLocation() {
        Entry selected = selectedEntry();
        return selected == null || selected.location() == null ? lastLocation : selected.location();
    }

    private Entry selectedEntry() {
        var selected = tree.getSelectionModel().getSelectedItem();
        return selected == null ? null : selected.getValue();
    }

    private void select(TreeItem<Entry> item) {
        updatingTree = true;
        if (item != null) {
            tree.getSelectionModel().select(item);
            if (item.getValue().location() != null) {
                lastLocation = item.getValue().location();
            }
        } else {
            tree.getSelectionModel().clearSelection();
        }
        updatingTree = false;
    }

    private static TreeItem<Entry> node(Entry entry) {
        var item = new TreeItem<>(entry);
        item.setExpanded(true);
        return item;
    }

    private static boolean matches(TreeItem<Entry> item, String query) {
        Entry entry = item.getValue();
        String text = entry.method() == null ? entry.name() : entry.method() + " " + entry.name();
        if (text.toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        item.getChildren().removeIf(child -> !matches(child, query));
        return !item.getChildren().isEmpty();
    }

    private static TreeItem<Entry> find(TreeItem<Entry> root, Predicate<Entry> match) {
        for (var child : root.getChildren()) {
            if (match.test(child.getValue())) {
                return child;
            }
            var nested = find(child, match);
            if (nested != null) {
                return nested;
            }
        }
        return null;
    }

    private static BooleanBinding blank(TextField field) {
        return Bindings.createBooleanBinding(() -> field.getText().isBlank(), field.textProperty());
    }

    private record Entry(String name, String method, Location location, Long requestId, RequestDraft sample) {
        Item item() {
            if (requestId != null) {
                return new Item(Kind.REQUEST, requestId);
            }
            if (location == null) {
                return null;
            }
            return location.folderId() == null ? new Item(Kind.COLLECTION, location.collectionId())
                    : new Item(Kind.FOLDER, location.folderId());
        }
    }
    private record NamedDestination(String name, Location location) {}
    private record Target(Location location, String path) {
        @Override
        public String toString() { return path; }
    }
}

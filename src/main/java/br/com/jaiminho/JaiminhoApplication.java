package br.com.jaiminho;

import br.com.jaiminho.repository.WorkspaceRepository;
import br.com.jaiminho.view.RequestView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Objects;

public final class JaiminhoApplication extends Application {
    @Override
    public void start(Stage stage) {
        RequestView view;
        try {
            Path database = Path.of(System.getProperty("user.home"), ".jaiminho", "workspace.db");
            view = new RequestView(new WorkspaceRepository(database));
        } catch (IOException | SQLException error) {
            Alert alert = new Alert(Alert.AlertType.ERROR, "Não foi possível abrir o banco local do Jaiminho.");
            alert.setTitle("Jaiminho");
            alert.setHeaderText(null);
            alert.showAndWait();
            return;
        }
        Scene scene = new Scene(view.build(), 1320, 860);
        scene.getStylesheets().add(Objects.requireNonNull(
                getClass().getResource("/br/com/jaiminho/view/request.css")).toExternalForm());

        stage.setTitle("Jaiminho · Cliente de API para evitar a Fadiga");
        stage.getIcons().add(new Image(Objects.requireNonNull(
                getClass().getResource("jaiminho-icon.png")).toExternalForm()));
        stage.setMinWidth(920);
        stage.setMinHeight(680);
        stage.setScene(scene);
        stage.show();
    }
}

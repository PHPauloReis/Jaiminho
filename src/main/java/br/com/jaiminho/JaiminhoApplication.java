package br.com.jaiminho;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.Objects;

public final class JaiminhoApplication extends Application {
    @Override
    public void start(Stage stage) {
        Scene scene = new Scene(new RequestView().build(), 1320, 860);
        scene.getStylesheets().add(Objects.requireNonNull(
                getClass().getResource("/br/com/jaiminho/request.css")).toExternalForm());

        stage.setTitle("Jaiminho · Cliente de API para evitar a Fadiga");
        stage.setMinWidth(920);
        stage.setMinHeight(680);
        stage.setScene(scene);
        stage.show();
    }
}

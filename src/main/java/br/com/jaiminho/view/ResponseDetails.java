package br.com.jaiminho.view;

import br.com.jaiminho.model.RequestResult;
import javafx.geometry.HPos;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Window;

import java.time.Duration;
import java.util.Locale;

final class ResponseDetails {
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private ResponseDetails() {}

    static void showStatus(Window owner, int code) {
        Status status = description(code);
        String heading = status.reason().isEmpty() ? "HTTP " + code : code + " " + status.reason();
        show(owner, "Status HTTP", new VBox(8, label(heading, "response-detail-title"), detail(status.detail())), 320);
    }

    static void showDuration(Window owner, RequestResult result) {
        GridPane grid = new GridPane();
        grid.setHgap(18);
        grid.setVgap(10);
        ColumnConstraints names = new ColumnConstraints();
        names.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(names, new ColumnConstraints());
        addRow(grid, 0, "Tempo total", result.duration());
        VBox content = new VBox(12, grid);
        if (result.timing() == null) {
            content.getChildren().add(detail("A resposta foi salva com o tempo total."));
        } else {
            var timing = result.timing();
            addRow(grid, 1, "Preparação", timing.preparation());
            addRow(grid, 2, "Envio até os cabeçalhos", timing.untilHeaders());
            addRow(grid, 3, "Recebimento do corpo", timing.body());
            content.getChildren().add(detail("O envio até os cabeçalhos inclui o tempo de conexão e a espera pelo servidor."));
        }
        show(owner, "Tempo de resposta", content, 370);
    }

    private static void addRow(GridPane grid, int row, String name, Duration time) {
        Label value = label(milliseconds(time), "response-detail-value");
        GridPane.setHalignment(value, HPos.RIGHT);
        grid.addRow(row, label(name, row == 0 ? "response-detail-title" : "response-detail-text"), value);
    }

    private static String milliseconds(Duration duration) {
        return String.format(PT_BR, "%.2f ms", duration.toNanos() / 1_000_000.0);
    }

    private static Label detail(String text) {
        Label label = label(text, "response-detail-text");
        label.setWrapText(true);
        return label;
    }

    private static Label label(String text, String style) {
        Label label = new Label(text);
        label.getStyleClass().add(style);
        return label;
    }

    private static void show(Window owner, String title, VBox content, double width) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setTitle(title);
        dialog.setHeaderText(null);
        var pane = dialog.getDialogPane();
        pane.setPrefWidth(width);
        pane.getStylesheets().setAll(owner.getScene().getStylesheets());
        pane.setContent(content);
        pane.getButtonTypes().add(new ButtonType("Fechar", ButtonBar.ButtonData.CANCEL_CLOSE));
        dialog.show();
    }

    private static Status description(int code) {
        return switch (code) {
            case 200 -> new Status("OK", "O servidor processou a requisição com sucesso.");
            case 201 -> new Status("Created", "A requisição criou um recurso no servidor.");
            case 202 -> new Status("Accepted", "O servidor aceitou a requisição para processamento posterior.");
            case 204 -> new Status("No Content", "O servidor processou a requisição sem retornar um corpo.");
            case 206 -> new Status("Partial Content", "O servidor retornou a parte solicitada do recurso.");
            case 301 -> new Status("Moved Permanently", "O recurso mudou de endereço permanentemente.");
            case 302 -> new Status("Found", "O recurso está disponível temporariamente em outro endereço.");
            case 303 -> new Status("See Other", "O resultado pode ser consultado no endereço indicado pelo servidor.");
            case 304 -> new Status("Not Modified", "O recurso não mudou em relação à versão consultada.");
            case 307 -> new Status("Temporary Redirect", "O servidor indica um redirecionamento temporário com o mesmo método.");
            case 308 -> new Status("Permanent Redirect", "O servidor indica um redirecionamento permanente com o mesmo método.");
            case 400 -> new Status("Bad Request", "O servidor não pôde processar a requisição devido a um erro nela.");
            case 401 -> new Status("Unauthorized", "O recurso exige credenciais válidas de autenticação.");
            case 403 -> new Status("Forbidden", "O servidor entendeu a requisição e recusou o acesso.");
            case 404 -> new Status("Not Found", "O servidor não encontrou o recurso solicitado.");
            case 405 -> new Status("Method Not Allowed", "O recurso não aceita o método HTTP utilizado.");
            case 408 -> new Status("Request Timeout", "O servidor encerrou a espera pela requisição completa.");
            case 409 -> new Status("Conflict", "A requisição conflita com o estado atual do recurso.");
            case 410 -> new Status("Gone", "O recurso foi removido e provavelmente não voltará a estar disponível.");
            case 413 -> new Status("Content Too Large", "O conteúdo enviado excede o tamanho aceito pelo servidor.");
            case 415 -> new Status("Unsupported Media Type", "O formato do conteúdo enviado não é aceito pelo recurso.");
            case 422 -> new Status("Unprocessable Content", "O servidor entendeu o conteúdo, mas não conseguiu processar suas instruções.");
            case 429 -> new Status("Too Many Requests", "O limite de requisições do servidor foi atingido.");
            case 500 -> new Status("Internal Server Error", "O servidor encontrou um erro ao processar a requisição.");
            case 501 -> new Status("Not Implemented", "O servidor não oferece a funcionalidade necessária.");
            case 502 -> new Status("Bad Gateway", "O intermediário recebeu uma resposta inválida de outro servidor.");
            case 503 -> new Status("Service Unavailable", "O serviço está temporariamente indisponível.");
            case 504 -> new Status("Gateway Timeout", "O intermediário não recebeu uma resposta em tempo hábil.");
            default -> new Status("", switch (code / 100) {
                case 1 -> "Resposta informativa do servidor.";
                case 2 -> "A requisição foi concluída com sucesso.";
                case 3 -> "A resposta indica redirecionamento ou reutilização de um recurso.";
                case 4 -> "O servidor indicou um erro na requisição.";
                case 5 -> "O servidor indicou um erro no processamento da requisição.";
                default -> "Código HTTP retornado pelo servidor.";
            });
        };
    }

    private record Status(String reason, String detail) {}
}

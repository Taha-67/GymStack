package in.ironline.ui;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

final class AuthView {
    private AuthView() {}

    static HBox header(String context, Node... actions) {
        HBox bar = Ui.row(12, Glyph.mark(28), Ui.label("GymStack", "brand-word"),
                Ui.label(context, "auth-context"), Ui.space());
        bar.getChildren().addAll(actions);
        bar.getStyleClass().addAll("top-bar", "auth-header");
        return bar;
    }

    static BorderPane screen(HBox header, Node card) {
        VBox content = new VBox(card);
        content.getStyleClass().add("auth-content");
        ScrollPane scroll = new ScrollPane(content);
        scroll.getStyleClass().add("auth-scroll");
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        var screen = new BorderPane(scroll);
        screen.setTop(header);
        screen.getStyleClass().add("auth-shell");
        return screen;
    }

    static VBox card(String heading, String description, Node... details) {
        VBox card = new VBox(16, heading(heading, description));
        card.getChildren().addAll(details);
        card.getStyleClass().add("auth-card");
        return card;
    }

    static VBox heading(String title, String description) {
        return new VBox(6, Ui.wrapped(title, "auth-title"), Ui.wrapped(description, "auth-description"));
    }

    static VBox field(String title, Control input) {
        Label label = Ui.label(title, "auth-field-label");
        label.setLabelFor(input);
        input.setMaxWidth(Double.MAX_VALUE);
        return new VBox(5, label, input);
    }

    static Label feedback() {
        Label error = Ui.wrapped("", "form-error");
        error.visibleProperty().bind(error.textProperty().isNotEmpty());
        error.managedProperty().bind(error.visibleProperty());
        return error;
    }

    static void dialog(GymApp app, Dialog<?> dialog, Node content) {
        dialog.initOwner(app.stage());
        var pane = dialog.getDialogPane();
        app.applyAppearance(pane.getStylesheets());
        pane.getStyleClass().addAll("gymstack-dialog", "auth-dialog");
        pane.setContent(content);
        pane.setPrefWidth(510);
    }

    static void focus(Node target) {
        Platform.runLater(target::requestFocus);
    }
}

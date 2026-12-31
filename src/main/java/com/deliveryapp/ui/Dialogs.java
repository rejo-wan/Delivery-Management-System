package com.deliveryapp.ui;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.Optional;

/** Modal message boxes and text prompts equivalent to QMessageBox and QInputDialog::getText. */
public final class Dialogs {
    private Dialogs() {
    }

    private static Alert alert(Window owner, Alert.AlertType type, String title, String text) {
        Alert a = new Alert(type);
        if (owner != null) {
            a.initOwner(owner);
        }
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(text);
        a.getDialogPane().getStylesheets().add(Theme.stylesheet());
        a.getDialogPane().getStyleClass().add("message-box");
        a.getDialogPane().setMinWidth(340);
        return a;
    }

    /** QMessageBox::information */
    public static void info(Window owner, String title, String text) {
        alert(owner, Alert.AlertType.INFORMATION, title, text).showAndWait();
    }

    /** QMessageBox::warning */
    public static void warning(Window owner, String title, String text) {
        alert(owner, Alert.AlertType.WARNING, title, text).showAndWait();
    }

    /**
     * QInputDialog::getText. An empty Optional means the user cancelled (ok == false in Qt); an OK
     * press with an empty field returns an empty string.
     */
    public static Optional<String> getText(Window owner, String title, String label, boolean password,
                                           String initial) {
        Dialog<String> dialog = new Dialog<>();
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setTitle(title);
        dialog.getDialogPane().getStylesheets().add(Theme.stylesheet());
        dialog.getDialogPane().getStyleClass().add("message-box");

        TextField field = password ? new PasswordField() : new TextField();
        field.setText(initial == null ? "" : initial);
        field.setPrefColumnCount(26);
        Label l = new Label(label);
        VBox box = new VBox(8, l, field);
        box.setPadding(new Insets(14, 18, 6, 18));
        dialog.getDialogPane().setContent(box);

        ButtonType ok = new ButtonType("OK", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ok, ButtonType.CANCEL);
        Node okBtn = dialog.getDialogPane().lookupButton(ok);
        if (okBtn instanceof Button b) {
            b.setDefaultButton(true);
        }
        dialog.setResultConverter(bt -> bt == ok ? field.getText() : null);
        dialog.setOnShown(e -> field.requestFocus());
        return dialog.showAndWait();
    }
}

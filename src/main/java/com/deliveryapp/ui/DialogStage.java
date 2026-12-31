package com.deliveryapp.ui;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

/** Base for the custom modal dialogs (QDialog equivalents). {@link #exec()} returns true when accepted. */
abstract class DialogStage {
    protected final Stage stage = new Stage();
    private boolean accepted;

    protected DialogStage(Window owner, String title, double width, double height) {
        if (owner != null) {
            stage.initOwner(owner);
            stage.initModality(Modality.WINDOW_MODAL);
        } else {
            stage.initModality(Modality.APPLICATION_MODAL);
        }
        stage.setTitle(title);
        stage.setWidth(width);
        stage.setHeight(height);
        stage.setMinWidth(Math.min(width, 380));
        stage.setMinHeight(Math.min(height, 300));
    }

    protected final void setContent(Parent root) {
        root.getStyleClass().add("dialog-bg");
        Scene scene = new Scene(root);
        scene.getStylesheets().add(Theme.stylesheet());
        // Esc closes a QDialog with reject()
        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                reject();
                e.consume();
            }
        });
        stage.setScene(scene);
    }

    protected final void accept() {
        accepted = true;
        stage.close();
    }

    protected final void reject() {
        accepted = false;
        stage.close();
    }

    /** QDialog::exec(): blocks until closed; true when accept() was called. */
    public boolean exec() {
        accepted = false;
        stage.showAndWait();
        return accepted;
    }

    protected Window window() {
        return stage;
    }
}

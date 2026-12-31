package com.deliveryapp;

import com.deliveryapp.backend.DeliveryBackend;
import com.deliveryapp.ui.MainWindow;
import javafx.application.Application;
import javafx.stage.Stage;

/** JavaFX entry point (port of main.cpp). Data location: see {@code DataStore.defaultDir()} (CSV files). */
public final class App extends Application {
    @Override
    public void start(Stage stage) {
        MainWindow window = new MainWindow(stage, new DeliveryBackend());
        stage.show();
        window.reportStartupProblems();
    }

    public static void main(String[] args) {
        launch(args);
    }
}

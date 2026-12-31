package com.deliveryapp.ui;

import com.deliveryapp.backend.DeliveryBackend;
import com.deliveryapp.persistence.DataStore;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/** Port of mainwindow.cpp: owns the backend and a stack of four screens (only one visible). */
public final class MainWindow {
    private final DeliveryBackend backend;
    private final Stage stage;
    private final StackPane stack = new StackPane();
    private final LandingView landing;
    private final AdminDashboard admin;
    private final CustomerDashboard customer;
    private final DeliverymanDashboard deliveryman;
    private Screen current;
    private final boolean dataUnreadable;

    public MainWindow(Stage stage, DeliveryBackend backend) {
        this.stage = stage;
        this.backend = backend;
        dataUnreadable = backend.loadData() == DataStore.LoadOutcome.READ_FAILED;

        landing = new LandingView(this::showAuthDialog);
        admin = new AdminDashboard(backend);
        customer = new CustomerDashboard(backend);
        deliveryman = new DeliverymanDashboard(backend);
        admin.setReturnToMainCallback(this::showLandingPage);
        customer.setReturnToMainCallback(this::showLandingPage);
        deliveryman.setReturnToMainCallback(this::showLandingPage);

        for (Screen s : new Screen[] {landing, admin, customer, deliveryman}) {
            stack.getChildren().add(s.node());
            Motion.setShown(s.node(), false);
        }
        show(landing);

        Scene scene = new Scene(stack, 1180, 760);
        scene.getStylesheets().add(Theme.stylesheet());
        stage.setTitle("Delivery Management System");
        stage.setScene(scene);
        stage.setMinWidth(480);
        stage.setMinHeight(640);
        stage.setOnHidden(e -> shutdown());
    }

    public DeliveryBackend backend() {
        return backend;
    }

    public Stage stage() {
        return stage;
    }

    private void show(Screen next) {
        if (current != null) {
            Motion.setShown(current.node(), false);
            current.onHidden();
        }
        current = next;
        Node n = next.node();
        Motion.setShown(n, true);
        next.onShown();
        Motion.enter(n);
    }

    /** Tells the user when the stored data could not be read (nothing is overwritten in that case). */
    public void reportStartupProblems() {
        if (dataUnreadable) {
            Dialogs.warning(stage, "Data could not be read", "The data files in\n" + backend.dataDir()
                    + "\ncould not be read. Nothing has been changed and nothing will be saved.\n"
                    + "Close any program using the files (or repair them), then restart.");
        }
    }

    void showLandingPage() {
        backend.logout();
        show(landing);
    }

    void showAuthDialog(String role) {
        AuthDialog dialog = new AuthDialog(backend, role, stage);
        if (!dialog.exec() || !dialog.didLoginSucceed()) {
            return;
        }
        switch (role) {
            case "admin":
                admin.setAdmin(dialog.loggedInUserId());
                show(admin);
                break;
            case "customer":
                customer.setCustomer(dialog.loggedInUserId());
                show(customer);
                break;
            case "deliveryman":
                deliveryman.setDeliveryman(dialog.loggedInUserId());
                show(deliveryman);
                break;
            default:
                break;
        }
    }

    /** Stops every animation when the window closes. */
    public void shutdown() {
        if (current != null) {
            current.onHidden();
        }
    }

    /** For tests: the currently visible screen. */
    Screen current() {
        return current;
    }
}

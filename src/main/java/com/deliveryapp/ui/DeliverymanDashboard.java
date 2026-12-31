package com.deliveryapp.ui;

import com.deliveryapp.backend.DeliveryBackend;
import com.deliveryapp.backend.Results.Op;
import com.deliveryapp.model.Order;
import com.deliveryapp.model.OrderEntry;
import com.deliveryapp.model.User;
import com.deliveryapp.util.Fmt;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Port of deliverymandashboard.cpp. */
public final class DeliverymanDashboard extends DashboardBase {
    private final DeliveryBackend backend;
    private String currentDeliverymanId = "";

    private final Label assignedSectionLabel = new Label("✅  My Accepted / Assigned Orders");
    private final Label availableSectionLabel = new Label("📋  Available Approved Orders");
    private final OrderTable assignedTable = new OrderTable(44, true, 0, OrderTable.Selection.SINGLE_ROW);
    private final OrderTable availableTable = new OrderTable(44, true, 0, OrderTable.Selection.SINGLE_ROW);
    private final ComboBox<String> statusCombo = new ComboBox<>();
    private final Button viewAssignedButton = Widgets.actionCard(Icons.Id.BAG, "My\nAccepted Orders", "", "ac-purple");
    private final Button viewAvailableButton = Widgets.actionCard(Icons.Id.BOX, "Available\nOrders", "", "ac-green");
    private final Button searchButton = Widgets.actionCard(Icons.Id.SEARCH, "Search\nMy Order", "", "ac-blue");
    private final Button changePasswordButton = Widgets.actionCard(Icons.Id.LOCK, "Change\nPassword", "", "ac-slate");
    private final Button acceptButton = Widgets.iconButton("Accept Selected Order", Icons.Id.CHECK_CIRCLE, 20, "btn-cta", "cta-green");
    private final Button updateStatusButton = Widgets.iconButton("Update Status", Icons.Id.SYNC, 18, "btn-cta", "cta-purple");
    private final Button markReceivedButton = Widgets.iconButton("Mark Money Received", Icons.Id.WALLET, 20, "btn-cta", "cta-orange");
    private final Button submitCashButton = Widgets.iconButton("Submit Cash to Admin", Icons.Id.BANK, 20, "btn-cta", "cta-blue");

    // display-only: shows the real status of the order that is currently selected / focused
    private final WelcomeBanner banner;
    private final Stepper stepper = new Stepper(new String[] {"Order Accepted", "On the Way", "Delivered"},
            new Icons.Id[] {Icons.Id.CHECK_CIRCLE, Icons.Id.TRUCK, Icons.Id.PIN});
    private final Label progressNote = new Label("Select an order to see its delivery progress.");

    private String journeyTrackingId;
    private boolean active;

    public DeliverymanDashboard(DeliveryBackend backend) {
        super(DashTheme.DELIVERYMAN);
        this.backend = backend;

        Label line1 = new Label("Accept available orders, update delivery status, and manage your account.");
        line1.getStyleClass().add("banner-sub");
        line1.setWrapText(true);
        Label forLbl = new Label("For");
        forLbl.getStyleClass().add("banner-sub");
        Label cod = new Label("COD");
        cod.getStyleClass().add("cod-chip");
        Label rest = new Label("orders: mark money received, then submit cash to admin.");
        rest.getStyleClass().add("banner-sub");
        HBox line2 = new HBox(7, forLbl, cod, rest);
        line2.setAlignment(Pos.CENTER_LEFT);
        VBox sub = new VBox(5, line1, line2);
        banner = new WelcomeBanner("banner-dm", null, "dm_banner_right.png", sub);
        banner.setTitle("Welcome, ", "Delivery Man", "!");

        VBox actionsBox = Widgets.section(Icons.Id.BOLT, "Quick Actions");
        actionsBox.getChildren().add(Widgets.actionGrid(16, viewAssignedButton, viewAvailableButton, searchButton, changePasswordButton));

        VBox statusBox = Widgets.section(Icons.Id.WALLET, "Order Status & Payment Actions");
        statusCombo.getItems().addAll("Accepted", "In Transit", "Delivered");
        statusCombo.getSelectionModel().selectFirst();
        statusCombo.setMinHeight(42);
        statusCombo.setMinWidth(220);
        statusCombo.setMaxWidth(Double.MAX_VALUE);

        // left column: accept + COD flow
        Label codLbl = new Label("COD Payment:");
        codLbl.getStyleClass().add("field-caption");
        HBox codButtons = new HBox(12, markReceivedButton, submitCashButton);
        for (Button cb : new Button[] {markReceivedButton, submitCashButton}) {
            cb.setMaxWidth(Double.MAX_VALUE);
            cb.setMinWidth(Region.USE_PREF_SIZE);
            HBox.setHgrow(cb, Priority.ALWAYS);
        }
        VBox codRow = new VBox(8, codLbl, codButtons);
        Region codIcon = Icons.of(Icons.Id.INFO, 18);
        codIcon.getStyleClass().add("hint-icon");
        Label codHint = new Label("COD: Select order → Mark Money Received (cash in hand) → Submit Cash to Admin (hand over to admin)");
        codHint.getStyleClass().add("hint-text");
        codHint.setWrapText(true);
        HBox hintBox = new HBox(10, codIcon, codHint);
        hintBox.setAlignment(Pos.CENTER_LEFT);
        hintBox.getStyleClass().add("hint-box");
        HBox acceptRow = new HBox(acceptButton);
        VBox left = new VBox(16, acceptRow, codRow, hintBox);
        left.setAlignment(Pos.TOP_LEFT);

        // right column: status selector + progress
        Region truckIcon = Icons.of(Icons.Id.TRUCK, 22);
        truckIcon.getStyleClass().add("section-icon");
        Label statusLbl = new Label("Delivery Status:");
        statusLbl.getStyleClass().add("status-heading");
        HBox statusHead = new HBox(10, truckIcon, statusLbl);
        statusHead.setAlignment(Pos.CENTER_LEFT);
        HBox selectRow = new HBox(14, statusCombo, updateStatusButton);
        selectRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(statusCombo, Priority.ALWAYS);
        progressNote.getStyleClass().add("progress-note");
        progressNote.setWrapText(true);
        VBox right = new VBox(12, statusHead, selectRow, stepper, progressNote);

        Region divider = new Region();
        divider.getStyleClass().add("vdivider");
        divider.setMinWidth(1);
        divider.setPrefWidth(1);
        divider.setMaxWidth(1);
        HBox cols = new HBox(26, left, divider, right);
        HBox.setHgrow(left, Priority.ALWAYS);
        HBox.setHgrow(right, Priority.ALWAYS);
        left.setPrefWidth(10);
        right.setPrefWidth(10);
        left.setMinWidth(380);
        right.setMinWidth(380);
        statusBox.getChildren().add(cols);

        assignedSectionLabel.getStyleClass().add("section-title");
        availableSectionLabel.getStyleClass().add("section-title");
        for (javafx.scene.Node n : new javafx.scene.Node[] {assignedSectionLabel, availableSectionLabel,
                assignedTable, availableTable}) {
            Motion.setShown(n, false);
        }

        content.getChildren().addAll(banner, actionsBox, statusBox, assignedSectionLabel, assignedTable,
                availableSectionLabel, availableTable);

        viewAssignedButton.setOnAction(e -> showAssignedOnly());
        viewAvailableButton.setOnAction(e -> showAvailableOnly());
        acceptButton.setOnAction(e -> handleAcceptSelectedOrder());
        updateStatusButton.setOnAction(e -> handleUpdateSelectedStatus());
        markReceivedButton.setOnAction(e -> handleMarkMoneyReceived());
        submitCashButton.setOnAction(e -> handleSubmitCashToAdmin());
        searchButton.setOnAction(e -> handleSearch());
        changePasswordButton.setOnAction(e -> showChangePasswordDialog());

        assignedTable.getSelectionModel().selectedIndexProperty().addListener((o, a, b) -> followSelection(assignedTable, b));
        availableTable.getSelectionModel().selectedIndexProperty().addListener((o, a, b) -> followSelection(availableTable, b));
    }

    public void setDeliveryman(String deliverymanId) {
        currentDeliverymanId = deliverymanId;
        String name = deliverymanId;
        Optional<User> u = backend.getUser(deliverymanId);
        if (u.isPresent() && !u.get().name.isEmpty()) {
            name = u.get().name;
        }
        banner.setTitle("Welcome, ", name, "!");
        for (javafx.scene.Node n : new javafx.scene.Node[] {assignedTable, availableTable, assignedSectionLabel,
                availableSectionLabel}) {
            Motion.setShown(n, false);
        }
        journeyTrackingId = null;
        syncJourney();
    }

    private void showAssignedOnly() {
        Motion.setShown(availableSectionLabel, false);
        Motion.setShown(availableTable, false);
        boolean wasHidden = !assignedTable.isVisible();
        Motion.setShown(assignedSectionLabel, true);
        Motion.setShown(assignedTable, true);
        refreshAssignedOrders();
        if (wasHidden) {
            Motion.reveal(assignedTable);
        }
    }

    private void showAvailableOnly() {
        Motion.setShown(assignedSectionLabel, false);
        Motion.setShown(assignedTable, false);
        boolean wasHidden = !availableTable.isVisible();
        Motion.setShown(availableSectionLabel, true);
        Motion.setShown(availableTable, true);
        refreshAvailableOrders();
        if (wasHidden) {
            Motion.reveal(availableTable);
        }
    }

    // ---------------------------------------------------------------- tables

    private static final List<String> HEADERS = List.of("Tracking ID", "From", "To", "Status", "Customer ID",
            "Weight", "Charge", "Pay Method", "Pay Status");

    private void fill(OrderTable table, List<OrderEntry> list, String emptyMessage) {
        if (list.isEmpty()) {
            table.showMessage(emptyMessage);
            return;
        }
        List<OrderTable.Row> rows = new ArrayList<>();
        for (OrderEntry item : list) {
            Order o = item.order();
            OrderTable.Row r = new OrderTable.Row();
            r.add(item.trackingId());
            r.add(o.fromDetails);
            r.add(o.toDetails);
            r.add(o.status, Theme.bold(Theme.statusColorDeliveryman(o.status)));
            r.add(o.customerId);
            r.add(Fmt.qtFixed(o.weightKg, 2) + " KG");
            r.add("BDT " + Fmt.qtFixed(o.deliveryCharge, 2));
            r.add(o.paymentMethod.isEmpty() ? "—" : o.paymentMethod);
            r.add(o.paymentStatus.isEmpty() ? "—" : o.paymentStatus, Theme.bold(Theme.deliverymanPayColor(o.paymentStatus)));
            rows.add(r);
        }
        table.showRows(HEADERS, rows);
    }

    public void refreshAssignedOrders() {
        fill(assignedTable, backend.getDeliverymanOrdersSortedByStatus(currentDeliverymanId), "No orders accepted yet.");
        syncJourney();
    }

    public void refreshAvailableOrders() {
        fill(availableTable, backend.getAvailableOrdersForDeliveryman(), "No approved unassigned orders are available.");
        syncJourney();
    }

    // ---------------------------------------------------------------- progress (display only)

    private void followSelection(OrderTable table, Number index) {
        if (index == null || index.intValue() < 0 || table.isMessageOnly()) {
            return;
        }
        String tid = table.cellText(index.intValue(), 0);
        if (tid != null) {
            journeyTrackingId = tid;
            syncJourney();
        }
    }

    private static int stageOf(String status) {
        switch (status) {
            case "Accepted":
                return 0;
            case "In Transit":
                return 1;
            case "Delivered":
                return 2;
            default:
                return -1;
        }
    }

    /** Re-reads the focused order from the backend so the progress always shows the real status. */
    private void syncJourney() {
        Optional<OrderEntry> e = journeyTrackingId == null ? Optional.empty()
                : backend.findOrderForDisplay(journeyTrackingId);
        if (e.isEmpty()) {
            stepper.setStage(-1);
            progressNote.setText("Select an order to see its delivery progress.");
            return;
        }
        String status = e.get().order().status;
        stepper.setStage(stageOf(status));
        stepper.setActive(active);
        progressNote.setText("Order #" + journeyTrackingId + " — " + status);
    }

    // ---------------------------------------------------------------- handlers

    private void handleAcceptSelectedOrder() {
        int row = availableTable.currentRow();
        if (row < 0 || availableTable.columnCount() < 7) {
            Dialogs.warning(window(), "Error", "Select an available order first.");
            return;
        }
        String tracking = availableTable.cellText(row, 0);
        if (tracking == null) {
            return;
        }
        Op r = backend.acceptDelivery(tracking, currentDeliverymanId);
        if (r.ok()) {
            Dialogs.info(window(), "Success", r.message());
            journeyTrackingId = tracking;
            showAssignedOnly();
        } else {
            Dialogs.warning(window(), "Error", r.message());
            refreshAvailableOrders();
        }
    }

    private void handleUpdateSelectedStatus() {
        int row = assignedTable.currentRow();
        if (row < 0 || assignedTable.columnCount() < 7) {
            Dialogs.warning(window(), "Error", "Select one of your accepted orders first.");
            return;
        }
        String tracking = assignedTable.cellText(row, 0);
        if (tracking == null) {
            return;
        }
        Op r = backend.updateDeliveryStatus(tracking, currentDeliverymanId, statusCombo.getValue());
        if (r.ok()) {
            Dialogs.info(window(), "Success", r.message());
            journeyTrackingId = tracking;
            refreshAssignedOrders();
        } else {
            Dialogs.warning(window(), "Error", r.message());
        }
    }

    private void handleMarkMoneyReceived() {
        int row = assignedTable.currentRow();
        if (row < 0 || assignedTable.columnCount() < 7) {
            Dialogs.warning(window(), "Error", "Select a COD order from your accepted orders first.");
            return;
        }
        String tracking = assignedTable.cellText(row, 0);
        if (tracking == null) {
            return;
        }
        Op r = backend.markMoneyReceived(tracking, currentDeliverymanId);
        if (r.ok()) {
            Dialogs.info(window(), "Success", r.message());
            refreshAssignedOrders();
        } else {
            Dialogs.warning(window(), "Error", r.message());
        }
    }

    private void handleSubmitCashToAdmin() {
        int row = assignedTable.currentRow();
        if (row < 0 || assignedTable.columnCount() < 7) {
            Dialogs.warning(window(), "Error", "Select a COD order from your accepted orders first.");
            return;
        }
        String tracking = assignedTable.cellText(row, 0);
        if (tracking == null) {
            return;
        }
        Op r = backend.submitCashToAdmin(tracking, currentDeliverymanId);
        if (r.ok()) {
            Dialogs.info(window(), "Cash Submitted", r.message());
            refreshAssignedOrders();
        } else {
            Dialogs.warning(window(), "Error", r.message());
        }
    }

    private void handleSearch() {
        SearchDialog dialog = new SearchDialog("Search My Accepted Order by Tracking ID", window());
        if (!dialog.exec()) {
            return;
        }
        String searchId = dialog.trackingId();
        String algoMsg = "Using preserved Linear Search on your accepted-order list...";
        Optional<OrderEntry> result = backend.searchDeliveryOrders(currentDeliverymanId, searchId);
        if (result.isPresent()) {
            dialog.setResultFound(algoMsg, result.get());
        } else {
            dialog.setResultNotFound(algoMsg,
                    "Order with Tracking ID '" + searchId + "' not found in your accepted orders!");
        }
        dialog.exec();
    }

    private void showChangePasswordDialog() {
        Optional<String> oldPass = Dialogs.getText(window(), "Change Password", "Old password:", true, "");
        if (oldPass.isEmpty()) {
            return;
        }
        Optional<String> newPass = Dialogs.getText(window(), "Change Password", "New password:", true, "");
        if (newPass.isEmpty()) {
            return;
        }
        Op r = backend.changePassword(currentDeliverymanId, oldPass.get(), newPass.get());
        if (r.ok()) {
            Dialogs.info(window(), "Success", r.message());
        } else {
            Dialogs.warning(window(), "Error", r.message());
        }
    }

    @Override
    public void onShown() {
        super.onShown();
        active = true;
        stepper.setActive(true);
    }

    @Override
    public void onHidden() {
        super.onHidden();
        active = false;
        stepper.setActive(false);
    }
}

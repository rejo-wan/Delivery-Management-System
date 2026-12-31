package com.deliveryapp.ui;

import com.deliveryapp.backend.DeliveryBackend;
import com.deliveryapp.backend.Results.Op;
import com.deliveryapp.model.Order;
import com.deliveryapp.model.OrderEntry;
import com.deliveryapp.model.User;
import com.deliveryapp.util.Fmt;
import com.deliveryapp.validation.Validators;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Port of admindashboard.cpp. Like the source, the dashboard object is created once and
 * setAdmin() only stores the admin ID: the table visibility from an earlier session is not reset.
 */
public final class AdminDashboard extends DashboardBase {
    private final DeliveryBackend backend;
    private String currentAdminId = "";

    private final Label infoLabel = new Label("ℹ  Click a Quick Action button above to load order data.");
    private final Label pendingLabel = new Label("📋  Pending Orders — Awaiting Approval");
    private final Label allLabel = new Label("📦  All Orders");
    private final OrderTable pendingTable = new OrderTable(50, false, 230, OrderTable.Selection.NONE);
    private final OrderTable allOrdersTable = new OrderTable(50, false, 230, OrderTable.Selection.NONE);
    private final Button viewPendingButton = Widgets.actionCard(Icons.Id.BOX, "View & Approve\nPending Orders", "Review new orders", "ac-purple");
    private final Button viewAllButton = Widgets.actionCard(Icons.Id.BOX, "View\nAll Orders", "Check all orders", "ac-green");
    private final Button searchButton = Widgets.actionCard(Icons.Id.SEARCH, "Search\nOrder", "Find by tracking ID", "ac-blue");
    private final Button changePasswordButton = Widgets.actionCard(Icons.Id.GEAR, "Change\nPassword", "Update your password", "ac-orange");
    private final Button saveConfigButton = Widgets.iconButton("Save Changes", Icons.Id.SAVE, 16, "btn-green");
    private final TextField chargeField = new TextField();
    private final TextField maxWeightField = new TextField();
    private final Label activeConfig = new Label();
    private final Label configNotice = new Label();

    // display-only overview (figures are read from the backend, never invented)
    private final WelcomeBanner banner;
    private final StatTile totalTile = new StatTile(Icons.Id.CART, "Total Orders", "all orders", "stat-purple");
    private final StatTile deliveredTile = new StatTile(Icons.Id.CHECK_CIRCLE, "Delivered Orders", "completed", "stat-green");
    private final StatTile pendingTile = new StatTile(Icons.Id.CLOCK, "Pending Orders", "awaiting approval", "stat-orange");
    private final VBox activityList = new VBox(2);

    public AdminDashboard(DeliveryBackend backend) {
        super(DashTheme.ADMIN);
        this.backend = backend;

        Label sub = new Label("Manage orders, users and system settings efficiently.");
        sub.getStyleClass().add("banner-sub");
        javafx.scene.Node leftArt = Art.viewH("admin_banner_left.png", WelcomeBanner.HEIGHT - 8);
        banner = new WelcomeBanner("banner-admin", leftArt, "admin_banner_right.png", sub);
        banner.setTitle("Welcome, ", "Admin", "!");

        VBox actionsBox = Widgets.section(Icons.Id.BOLT, "Quick Actions");
        actionsBox.setMaxHeight(Region.USE_PREF_SIZE);
        actionsBox.getChildren().add(Widgets.actionGrid(16, viewPendingButton, viewAllButton, searchButton, changePasswordButton));

        // System overview + order activity side by side
        VBox overview = Widgets.section(Icons.Id.BAR_CHART, "System Overview");
        HBox tiles = new HBox(0, totalTile, vline(), deliveredTile, vline(), pendingTile);
        tiles.setAlignment(Pos.CENTER);
        for (StatTile t : new StatTile[] {totalTile, deliveredTile, pendingTile}) {
            HBox.setHgrow(t, Priority.ALWAYS);
            t.setMaxWidth(Double.MAX_VALUE);
        }
        overview.getChildren().add(tiles);
        VBox.setVgrow(tiles, Priority.ALWAYS);

        VBox activity = Widgets.section(Icons.Id.CLOCK, "Order Activity");
        Button viewAllLink = Widgets.iconButton("View All", Icons.Id.ARROW_FORWARD, 14, "btn-link");
        viewAllLink.setContentDisplay(javafx.scene.control.ContentDisplay.RIGHT);
        // same action as the "View All Orders" quick action
        viewAllLink.setOnAction(e -> viewAllButton.fire());
        ((HBox) activity.getChildren().get(0)).getChildren().addAll(Widgets.spacer(), viewAllLink);
        activity.getChildren().add(activityList);
        HBox overviewRow = new HBox(18, overview, activity);
        HBox.setHgrow(overview, Priority.ALWAYS);
        HBox.setHgrow(activity, Priority.ALWAYS);
        overview.setPrefWidth(10);
        activity.setPrefWidth(10);
        overview.setMaxWidth(Double.MAX_VALUE);
        activity.setMaxWidth(Double.MAX_VALUE);
        overviewRow.setFillHeight(true);

        VBox configBox = Widgets.section(Icons.Id.WALLET, "Delivery Configuration");
        activeConfig.getStyleClass().add("config-active");
        activeConfig.setWrapText(true);
        saveConfigButton.setMinHeight(40);
        VBox saveCell = new VBox(5, new Label(" "), saveConfigButton);
        // wraps onto several lines in a narrow window
        FlowPane configRow = new FlowPane(18, 12,
                configCell("Delivery Charge Per KG (\u09F3)", chargeField),
                configCell("Maximum Parcel Weight (KG)", maxWeightField), saveCell);
        configNotice.getStyleClass().add("config-notice");
        configNotice.setWrapText(true);
        configNotice.setMaxWidth(Double.MAX_VALUE);
        Motion.setShown(configNotice, false);
        configBox.getChildren().addAll(activeConfig, configRow, configNotice);
        refreshConfig();

        infoLabel.getStyleClass().add("info-banner");
        infoLabel.setWrapText(true);
        infoLabel.setMaxWidth(Double.MAX_VALUE);
        pendingLabel.getStyleClass().add("section-title");
        allLabel.getStyleClass().add("section-title");
        for (javafx.scene.Node n : new javafx.scene.Node[] {pendingLabel, allLabel, pendingTable, allOrdersTable}) {
            Motion.setShown(n, false);
        }

        content.getChildren().addAll(banner, actionsBox, overviewRow, configBox, infoLabel, pendingLabel, pendingTable, allLabel, allOrdersTable);
        refreshOverview();

        viewPendingButton.setOnAction(e -> refreshPendingOrders());
        viewAllButton.setOnAction(e -> refreshAllOrders());
        searchButton.setOnAction(e -> showSearchDialog());
        changePasswordButton.setOnAction(e -> showChangePasswordDialog());
        saveConfigButton.setOnAction(e -> saveConfig());
        chargeField.setOnAction(e -> saveConfig());
        maxWeightField.setOnAction(e -> saveConfig());
    }

    // ---------------------------------------------------------------- delivery configuration

    private static VBox configCell(String caption, TextField field) {
        Label l = new Label(caption);
        l.getStyleClass().add("field-caption");
        l.setLabelFor(field);
        field.getStyleClass().add("config-field");
        field.setAccessibleText(caption);
        return new VBox(5, l, field);
    }

    private void refreshConfig() {
        String charge = Validators.plain(backend.getChargePerKg());
        String max = Validators.plain(backend.getMaxWeightKg());
        chargeField.setText(charge);
        maxWeightField.setText(max);
        activeConfig.setText("Current Active Configuration:   \u09F3" + charge
                + " per KG   \u2022   Maximum parcel weight " + max + " KG");
    }

    private void saveConfig() {
        Op r = backend.updateDeliveryConfig(chargeField.getText(), maxWeightField.getText());
        if (r.ok()) {
            refreshConfig();
        }
        configNotice.getStyleClass().removeAll("config-ok", "config-error");
        configNotice.getStyleClass().add(r.ok() ? "config-ok" : "config-error");
        configNotice.setText((r.ok() ? "\u2714  " : "\u2716  ") + r.message());
        Motion.setShown(configNotice, true);
        Motion.reveal(configNotice);
    }

    public void setAdmin(String adminId) {
        this.currentAdminId = adminId;
        String name = adminId;
        Optional<User> u = backend.getUser(adminId);
        if (u.isPresent() && !u.get().name.isEmpty()) {
            name = u.get().name;
        }
        banner.setTitle("Welcome, ", name, "!");
        refreshConfig();
        Motion.setShown(configNotice, false);
        refreshOverview();
    }

    private static Region vline() {
        Region r = new Region();
        r.getStyleClass().add("stat-divider");
        r.setMinWidth(1);
        r.setPrefWidth(1);
        r.setMaxWidth(1);
        return r;
    }

    // ---------------------------------------------------------------- overview (display only)

    /** Re-reads the order list from the backend and updates the figures and the activity list. */
    private void refreshOverview() {
        List<OrderEntry> all = backend.getAllOrdersSortedByStatus();
        int delivered = 0;
        int awaiting = 0;
        List<OrderEntry> payment = new ArrayList<>();
        List<OrderEntry> placed = new ArrayList<>();
        List<OrderEntry> moving = new ArrayList<>();
        List<OrderEntry> done = new ArrayList<>();
        for (OrderEntry e : all) {
            Order o = e.order();
            if (o.status.equals("Delivered")) {
                delivered++;
                done.add(e);
            } else if (o.status.equals("Placed")) {
                awaiting++;
                placed.add(e);
            } else {
                moving.add(e);
            }
            if (o.paymentStatus.equals("Submitted") || o.paymentStatus.equals("Verification Pending")) {
                payment.add(e);
            }
        }
        totalTile.setValue(all.size());
        deliveredTile.setValue(delivered);
        pendingTile.setValue(awaiting);

        activityList.getChildren().clear();
        int shown = 0;
        for (OrderEntry e : placed) {
            if (shown < 5) {
                activityList.getChildren().add(activityRow(Icons.Id.CART, "ac-ico-green",
                        "New order #" + e.trackingId() + " awaiting approval", e.order().status));
                shown++;
            }
        }
        for (OrderEntry e : payment) {
            if (shown < 5) {
                activityList.getChildren().add(activityRow(Icons.Id.WALLET, "ac-ico-orange",
                        "Payment for #" + e.trackingId() + " awaiting acceptance", e.order().paymentStatus));
                shown++;
            }
        }
        for (OrderEntry e : moving) {
            if (shown < 5) {
                activityList.getChildren().add(activityRow(Icons.Id.TRUCK, "ac-ico-blue",
                        "Order #" + e.trackingId() + " is " + e.order().status, e.order().status));
                shown++;
            }
        }
        for (OrderEntry e : done) {
            if (shown < 5) {
                activityList.getChildren().add(activityRow(Icons.Id.CHECK, "ac-ico-purple",
                        "Order #" + e.trackingId() + " delivered", e.order().status));
                shown++;
            }
        }
        if (shown == 0) {
            Label none = new Label("No orders yet.");
            none.getStyleClass().add("empty-note");
            activityList.getChildren().add(none);
        }
    }

    private static HBox activityRow(Icons.Id icon, String colorClass, String text, String badge) {
        StackPane dot = new StackPane(Icons.of(icon, 15));
        dot.getStyleClass().addAll("activity-dot", colorClass);
        dot.setMinSize(32, 32);
        dot.setPrefSize(32, 32);
        dot.setMaxSize(32, 32);
        Label t = new Label(text);
        t.getStyleClass().add("activity-text");
        Label b = new Label(badge);
        b.getStyleClass().add("activity-time");
        HBox row = new HBox(12, dot, t, Widgets.spacer(), b);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("activity-row");
        return row;
    }

    // ---------------------------------------------------------------- tables

    private static final List<String> HEADERS_BASE = List.of("Tracking ID", "From", "To", "Status",
            "Customer", "Weight", "Charge", "Deliveryman", "Assigned?",
            "Pay Method", "Pay Status", "Tx ID / Mobile");

    private void populateTable(OrderTable table, List<OrderEntry> orders, boolean showApproveButton) {
        List<String> headers = new ArrayList<>(HEADERS_BASE);
        headers.add(showApproveButton ? "Action" : "Actions");
        List<OrderTable.Row> rows = new ArrayList<>();
        for (OrderEntry item : orders) {
            Order o = item.order();
            String dm = o.assignedDeliverymanId.isEmpty() ? "Not Assigned" : o.assignedDeliverymanId;
            OrderTable.Row r = new OrderTable.Row();
            r.add(item.trackingId());
            r.add(o.fromDetails);
            r.add(o.toDetails);
            r.add(o.status, Theme.bold(Theme.statusColorFull(o.status)));
            r.add(o.customerId);
            r.add(Fmt.qtFixed(o.weightKg, 2) + " KG");

            String chargeStr = "BDT " + Fmt.qtFixed(o.deliveryCharge, 2);
            if (o.paymentMethod.equals("COD") && o.paymentStatus.equals("Submitted")) {
                r.add("−" + chargeStr, Theme.bold("#DC2626"));
            } else if (o.paymentStatus.equals("Payment Done")) {
                r.add("+" + chargeStr, Theme.bold("#059669"));
            } else {
                r.add(chargeStr);
            }
            r.add(dm);
            r.add(o.assignedDeliverymanId.isEmpty() ? "No" : "Yes");
            r.add(o.paymentMethod.isEmpty() ? "—" : o.paymentMethod);
            r.add(o.paymentStatus.isEmpty() ? "—" : o.paymentStatus, Theme.bold(Theme.adminPayColor(o.paymentStatus)));
            String txInfo = "—";
            if (!o.transactionId.isEmpty()) {
                txInfo = o.transactionId + (o.paymentMobile.isEmpty() ? "" : " / " + o.paymentMobile);
            }
            r.add(txInfo);
            r.add(""); // action column

            final String trackingId = item.trackingId();
            final boolean canAccept = o.paymentStatus.equals("Submitted") || o.paymentStatus.equals("Verification Pending");
            r.action(() -> buildActionCell(trackingId, showApproveButton, canAccept));
            rows.add(r);
        }
        table.showRows(headers, rows);
    }

    private HBox buildActionCell(String trackingId, boolean showApproveButton, boolean canAccept) {
        HBox cell = new HBox(6);
        cell.setPadding(new Insets(2, 4, 2, 4));
        cell.setAlignment(Pos.CENTER_LEFT);
        if (showApproveButton) {
            Button approve = Widgets.button("✔  Approve", "btn-cell-green");
            approve.setOnAction(e -> {
                Op r = backend.approveOrder(trackingId);
                if (r.ok()) {
                    Dialogs.info(window(), "Success", r.message());
                    refreshPendingOrders();
                } else {
                    Dialogs.warning(window(), "Error", r.message());
                }
            });
            cell.getChildren().add(approve);
        } else {
            Button details = Widgets.button("Details", "btn-cell-details");
            details.setOnAction(e -> showDeliverymanInfo(trackingId));
            cell.getChildren().add(details);
        }
        if (canAccept) {
            Button pay = Widgets.button("✅  Accept Pay", "btn-cell-pay");
            pay.setOnAction(e -> {
                Op r = backend.acceptPayment(trackingId);
                if (r.ok()) {
                    Dialogs.info(window(), "Payment Accepted", r.message());
                    // Refresh whichever table is visible (the source tests pendingTable->isHidden()).
                    if (!isHiddenNode(pendingTable)) {
                        refreshPendingOrders();
                    } else {
                        refreshAllOrders();
                    }
                } else {
                    Dialogs.warning(window(), "Error", r.message());
                }
            });
            cell.getChildren().add(pay);
        }
        return cell;
    }

    private static boolean isHiddenNode(javafx.scene.Node n) {
        return !n.isVisible();
    }

    public void refreshPendingOrders() {
        refreshOverview();
        Motion.setShown(allLabel, false);
        Motion.setShown(allOrdersTable, false);
        Motion.setShown(infoLabel, false);
        boolean wasHidden = !pendingTable.isVisible();
        Motion.setShown(pendingLabel, true);
        Motion.setShown(pendingTable, true);
        List<OrderEntry> pending = backend.getPendingOrders();
        populateTable(pendingTable, pending, true);
        if (pending.isEmpty()) {
            pendingTable.showMessage("No pending orders to approve.");
        }
        if (wasHidden) {
            Motion.reveal(pendingTable);
        }
    }

    public void refreshAllOrders() {
        refreshOverview();
        Motion.setShown(pendingLabel, false);
        Motion.setShown(pendingTable, false);
        Motion.setShown(infoLabel, false);
        boolean wasHidden = !allOrdersTable.isVisible();
        Motion.setShown(allLabel, true);
        Motion.setShown(allOrdersTable, true);
        List<OrderEntry> all = backend.getAllOrdersSortedByStatus();
        populateTable(allOrdersTable, all, false);
        if (all.isEmpty()) {
            allOrdersTable.showMessage("No orders found.");
        }
        if (wasHidden) {
            Motion.reveal(allOrdersTable);
        }
    }

    // ---------------------------------------------------------------- dialogs

    private void showDeliverymanInfo(String trackingId) {
        Optional<OrderEntry> result = backend.searchAllOrders(trackingId);
        if (result.isEmpty()) {
            return;
        }
        if (result.get().order().assignedDeliverymanId.isEmpty()) {
            Dialogs.info(window(), "Delivery Details", "No deliveryman has accepted this order yet.");
            return;
        }
        showUserInfo(result.get().order().assignedDeliverymanId, "Deliveryman Information");
    }

    private void showUserInfo(String userId, String title) {
        Optional<User> u = backend.getUser(userId);
        if (u.isEmpty()) {
            Dialogs.warning(window(), title, "User details not found.");
            return;
        }
        User user = u.get();
        String text = "Name:       " + user.name + "\n"
                + "User ID:    " + user.userId + "\n"
                + "Mobile:     " + user.mobile + "\n"
                + "Email:      " + user.email + "\n"
                + "Address:    " + user.address + "\n";
        if (!user.nid.isEmpty()) {
            text += "NID Number: " + user.nid + "\n";
        }
        Dialogs.info(window(), title, text);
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
        Op r = backend.changePassword(currentAdminId, oldPass.get(), newPass.get());
        if (r.ok()) {
            Dialogs.info(window(), "Success", r.message());
        } else {
            Dialogs.warning(window(), "Error", r.message());
        }
    }

    private void showSearchDialog() {
        SearchDialog dialog = new SearchDialog("Search Order by Tracking ID", window());
        if (!dialog.exec()) {
            return;
        }
        String searchId = dialog.trackingId();
        String algoMsg = "Using preserved Linear Search on the map-to-vector order list...";
        Optional<OrderEntry> result = backend.searchAllOrders(searchId);
        if (result.isPresent()) {
            dialog.setResultFound(algoMsg, result.get());
        } else {
            dialog.setResultNotFound(algoMsg, "Order with Tracking ID '" + searchId + "' not found!");
        }
        dialog.exec();
    }
}

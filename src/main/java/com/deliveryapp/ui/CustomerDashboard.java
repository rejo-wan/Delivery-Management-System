package com.deliveryapp.ui;

import com.deliveryapp.backend.DeliveryBackend;
import com.deliveryapp.backend.Results.Op;
import com.deliveryapp.backend.Results.Placed;
import com.deliveryapp.model.Order;
import com.deliveryapp.model.OrderEntry;
import com.deliveryapp.model.User;
import com.deliveryapp.util.Fmt;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Port of customerdashboard.cpp. */
public final class CustomerDashboard extends DashboardBase {
    private final DeliveryBackend backend;
    private String currentCustomerId = "";

    private final Label ordersTitle = new Label("📦  My Orders");
    private final OrderTable ordersTable = new OrderTable(46, false, 170, OrderTable.Selection.DEFAULT);
    private final Button placeOrderButton = Widgets.actionCard(Icons.Id.CART, "+ Place\nNew Order", "Shop and order now", "ac-green");
    private final Button viewOrdersButton = Widgets.actionCard(Icons.Id.BOX, "View\nMy Orders", "Check your orders", "ac-blue");
    private final Button searchButton = Widgets.actionCard(Icons.Id.SEARCH, "Search\nMy Order", "Find your order", "ac-purple");
    private final Button changePasswordButton = Widgets.actionCard(Icons.Id.LOCK, "Change\nPassword", "Update your password", "ac-slate");

    // display-only widgets: figures and tracking always come from the backend
    private final WelcomeBanner banner;
    private final StatTile totalTile = new StatTile(Icons.Id.BAG, "Total Orders", "all time", "stat-green");
    private final StatTile deliveredTile = new StatTile(Icons.Id.CHECK_CIRCLE, "Delivered Orders", "successful deliveries", "stat-blue");
    private final StatTile pendingTile = new StatTile(Icons.Id.CLOCK, "Pending Orders", "in progress", "stat-orange");
    private final Label trackId = new Label("No order selected");
    private final Label trackChip = new Label();
    private final Label trackInfo = new Label("Place a new order, or pick one in My Orders, to track it here.");
    private final Button trackButton = Widgets.iconButton("Track Order", Icons.Id.ARROW_FORWARD, 14, "btn-outline");
    private final Stepper stepper = new Stepper(
            new String[] {"Order Placed", "Approved", "Accepted", "In Transit", "Delivered"},
            new Icons.Id[] {Icons.Id.CART, Icons.Id.SHIELD_CHECK, Icons.Id.PERSON, Icons.Id.TRUCK, Icons.Id.PIN});

    /** Order whose status the tracker currently mirrors (display only). */
    private String journeyTrackingId;
    private boolean active;

    public CustomerDashboard(DeliveryBackend backend) {
        super(DashTheme.CUSTOMER);
        this.backend = backend;

        Label infoLabel = new Label("Place new orders, track deliveries, and manage your account.");
        infoLabel.getStyleClass().add("banner-sub");
        infoLabel.setWrapText(true);
        ImageView avatar = Art.viewH("customer_avatar.png", 132);
        StackPane avatarBox = new StackPane(avatar);
        avatarBox.setMinWidth(150);
        avatarBox.setPrefWidth(150);
        banner = new WelcomeBanner("banner-customer", avatarBox, "customer_banner_right.png", infoLabel);
        banner.setTitle("Welcome back, ", "Customer", "!");

        VBox actionsBox = Widgets.section(Icons.Id.BOLT, "Quick Actions");
        actionsBox.getChildren().add(Widgets.actionGrid(16, placeOrderButton, viewOrdersButton, searchButton, changePasswordButton));

        VBox summary = Widgets.section(Icons.Id.BAR_CHART, "Your Order Summary");
        HBox tiles = new HBox(14, totalTile, deliveredTile, pendingTile);
        for (StatTile t : new StatTile[] {totalTile, deliveredTile, pendingTile}) {
            HBox.setHgrow(t, Priority.ALWAYS);
            t.setMaxWidth(Double.MAX_VALUE);
            t.setPrefWidth(10);
        }
        summary.getChildren().add(tiles);

        VBox track = Widgets.section(Icons.Id.PIN, "Track Your Order");
        trackId.getStyleClass().add("track-id");
        trackChip.getStyleClass().add("status-chip");
        trackInfo.getStyleClass().add("track-info");
        trackInfo.setWrapText(true);
        trackChip.setManaged(false);
        trackChip.setVisible(false);
        VBox trackText = new VBox(6, trackId, trackChip, trackInfo);
        trackText.setAlignment(Pos.CENTER_LEFT);
        ImageView truck = Art.viewH("truck.png", 78);
        trackButton.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        HBox trackHead = new HBox(16, truck, trackText, Widgets.spacer(), trackButton);
        trackHead.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(trackText, Priority.SOMETIMES);
        VBox trackBody = new VBox(16, trackHead, stepper);
        trackBody.getStyleClass().add("track-body");
        trackBody.setPadding(new Insets(16, 18, 16, 18));
        track.getChildren().add(trackBody);

        HBox lower = new HBox(18, summary, track);
        HBox.setHgrow(summary, Priority.ALWAYS);
        HBox.setHgrow(track, Priority.ALWAYS);
        summary.setPrefWidth(10);
        track.setPrefWidth(10);
        summary.setMaxWidth(Double.MAX_VALUE);
        track.setMaxWidth(Double.MAX_VALUE);
        summary.setMinWidth(300);
        track.setMinWidth(420);

        ordersTitle.getStyleClass().add("section-title");
        Motion.setShown(ordersTitle, false);
        Motion.setShown(ordersTable, false);

        content.getChildren().addAll(banner, actionsBox, lower, ordersTitle, ordersTable);

        // "Track Order" opens the same list as the "View My Orders" quick action
        trackButton.setOnAction(e -> viewOrdersButton.fire());
        refreshSummary();

        placeOrderButton.setOnAction(e -> handlePlaceOrder());
        viewOrdersButton.setOnAction(e -> {
            boolean wasHidden = !ordersTable.isVisible();
            Motion.setShown(ordersTitle, true);
            Motion.setShown(ordersTable, true);
            refreshMyOrders();
            if (wasHidden) {
                Motion.reveal(ordersTable);
            }
        });
        searchButton.setOnAction(e -> {
            hideOrders();
            handleSearch();
        });
        changePasswordButton.setOnAction(e -> {
            hideOrders();
            showChangePasswordDialog();
        });

        // Selecting a row only changes which order the journey card shows; it starts no business action.
        ordersTable.getSelectionModel().selectedIndexProperty().addListener((o, a, b) -> {
            if (b != null && b.intValue() >= 0 && !ordersTable.isMessageOnly()) {
                String tid = ordersTable.cellText(b.intValue(), 0);
                if (tid != null) {
                    showTrack(tid);
                }
            }
        });
    }

    private void hideOrders() {
        Motion.setShown(ordersTitle, false);
        Motion.setShown(ordersTable, false);
    }

    public void setCustomer(String customerId) {
        currentCustomerId = customerId;
        String name = customerId;
        Optional<User> u = backend.getUser(customerId);
        if (u.isPresent() && !u.get().name.isEmpty()) {
            name = u.get().name;
        }
        banner.setTitle("Welcome back, ", name, "!");
        hideOrders();
        journeyTrackingId = null;
        refreshSummary();
    }

    /**
     * Display only: re-reads this customer's orders from the backend, updates the three figures and points
     * the tracker at the focused order (or the first one when nothing is focused yet).
     */
    private void refreshSummary() {
        List<OrderEntry> mine = backend.getCustomerOrders(currentCustomerId);
        int delivered = 0;
        for (OrderEntry e : mine) {
            if (e.order().status.equals("Delivered")) {
                delivered++;
            }
        }
        totalTile.setValue(mine.size());
        deliveredTile.setValue(delivered);
        pendingTile.setValue(mine.size() - delivered);
        if (mine.isEmpty()) {
            showTrack(null);
            return;
        }
        String focus = journeyTrackingId;
        boolean present = focus != null && mine.stream().anyMatch(e -> e.trackingId().equals(focus));
        showTrack(present ? focus : mine.get(0).trackingId());
    }

    private static String payColor(String ps) {
        return Theme.customerPayColor(ps);
    }

    public void refreshMyOrders() {
        List<OrderEntry> myOrders = backend.getCustomerOrders(currentCustomerId);
        if (myOrders.isEmpty()) {
            ordersTable.showMessage("You have no orders yet. Click '➕ Place New Order' to get started.");
            journeyTrackingId = null;
            refreshSummary();
            return;
        }
        List<String> headers = List.of("Tracking ID", "From", "To", "Status", "Weight", "Charge",
                "Payment Method", "Payment Status", "Transaction ID", "Pay Mobile", "DM Name", "DM Mobile", "Action");
        List<OrderTable.Row> rows = new ArrayList<>();
        for (OrderEntry item : myOrders) {
            Order o = item.order();
            OrderTable.Row r = new OrderTable.Row();
            r.add(item.trackingId());
            r.add(o.fromDetails);
            r.add(o.toDetails);
            r.add(o.status, Theme.bold(Theme.statusColorFull(o.status)));
            r.add(Fmt.qtFixed(o.weightKg, 2) + " KG");
            r.add("BDT " + Fmt.qtFixed(o.deliveryCharge, 2));
            r.add(o.paymentMethod.isEmpty() ? "Not Selected" : o.paymentMethod);
            r.add(o.paymentStatus.isEmpty() ? "—" : o.paymentStatus, Theme.bold(payColor(o.paymentStatus)));
            r.add(o.transactionId.isEmpty() ? "—" : o.transactionId);
            r.add(o.paymentMobile.isEmpty() ? "—" : o.paymentMobile);
            if (o.assignedDeliverymanId.isEmpty()) {
                r.add("Not Assigned");
                r.add("—");
            } else {
                String dmName = o.assignedDeliverymanId;
                String dmMobile = "—";
                Optional<User> dm = backend.getUser(o.assignedDeliverymanId);
                if (dm.isPresent()) {
                    if (!dm.get().name.isEmpty()) {
                        dmName = dm.get().name;
                    }
                    if (!dm.get().mobile.isEmpty()) {
                        dmMobile = dm.get().mobile;
                    }
                }
                r.add(dmName);
                r.add(dmMobile);
            }
            if (o.paymentMethod.isEmpty()) {
                r.add("");
                final String tid = item.trackingId();
                r.action(() -> {
                    Button pay = Widgets.button("💳  Select Payment", "btn-cell-select");
                    pay.setOnAction(e -> handleSelectPayment(tid));
                    return pay;
                });
            } else {
                r.add("—");
            }
            rows.add(r);
        }
        ordersTable.showRows(headers, rows);

        // The tracker follows the backend status of the focused order (first order by default).
        refreshSummary();
    }

    private static int stageOf(String status) {
        switch (status) {
            case "Placed":
                return 0;
            case "Approved":
                return 1;
            case "Accepted":
                return 2;
            case "In Transit":
                return 3;
            case "Delivered":
                return 4;
            default:
                return -1;
        }
    }

    /** Points the tracker at one of this customer's orders (null = nothing to show). Read-only. */
    private void showTrack(String trackingId) {
        Optional<OrderEntry> e = trackingId == null ? Optional.empty() : backend.findOrderForDisplay(trackingId);
        if (e.isEmpty() || !e.get().order().customerId.equals(currentCustomerId)) {
            if (trackingId == null) {
                trackId.setText("No order selected");
                trackInfo.setText(backend.getCustomerOrders(currentCustomerId).isEmpty()
                        ? "You have no orders yet. Place a new order to track it here."
                        : "Pick an order in My Orders to track it here.");
                trackChip.setVisible(false);
                trackChip.setManaged(false);
                stepper.setStage(-1);
            }
            return;
        }
        Order o = e.get().order();
        journeyTrackingId = trackingId;
        trackId.setText("Order #" + trackingId);
        trackChip.setText(o.status);
        trackChip.setVisible(true);
        trackChip.setManaged(true);
        trackInfo.setText("To: " + o.toDetails + "   •   " + Fmt.qtFixed(o.weightKg, 2) + " KG   •   BDT "
                + Fmt.qtFixed(o.deliveryCharge, 2));
        stepper.setStage(stageOf(o.status));
        stepper.setActive(active);
    }

    // ---------------------------------------------------------------- handlers

    private void handlePlaceOrder() {
        PlaceOrderDialog dialog = new PlaceOrderDialog(backend.getChargePerKg(), backend.getMaxWeightKg(),
                window());
        if (!dialog.exec()) {
            return;
        }
        Placed placed = backend.placeOrder(currentCustomerId, dialog.sender(), dialog.receiver(), dialog.weightKg());
        if (!placed.ok()) {
            Dialogs.warning(window(), "Error", placed.message());
            return;
        }
        // Immediately set the payment method chosen in the dialog.
        Op pay = dialog.paymentMethod().equals("Card")
                ? backend.payByCard(placed.trackingId(), currentCustomerId, dialog.cardDetails())
                : backend.setPaymentMethod(placed.trackingId(), currentCustomerId, dialog.paymentMethod(),
                        dialog.transactionId(), dialog.paymentMobile());

        Dialogs.info(window(), "Order Placed", placed.message() + "\nTracking ID: " + placed.trackingId()
                + "\n\n" + pay.message());
        journeyTrackingId = placed.trackingId();
        Motion.setShown(ordersTitle, true);
        Motion.setShown(ordersTable, true);
        refreshMyOrders();
    }

    private void handleSelectPayment(String trackingId) {
        PaymentDialog dlg = new PaymentDialog(trackingId, window());
        if (!dlg.exec()) {
            return;
        }
        Op r = dlg.method().equals("Card")
                ? backend.payByCard(trackingId, currentCustomerId, dlg.cardDetails())
                : backend.setPaymentMethod(trackingId, currentCustomerId, dlg.method(), dlg.transactionId(), dlg.mobile());
        if (r.ok()) {
            Dialogs.info(window(), "Payment Set", r.message());
        } else {
            Dialogs.warning(window(), "Error", r.message());
        }
        refreshMyOrders();
    }

    private void handleSearch() {
        SearchDialog dialog = new SearchDialog("Search My Order by Tracking ID", window());
        if (!dialog.exec()) {
            return;
        }
        String searchId = dialog.trackingId();
        String algoMsg = "Using preserved Linear Search on your map-to-vector order list...";
        Optional<OrderEntry> result = backend.searchCustomerOrders(currentCustomerId, searchId);
        if (result.isPresent()) {
            dialog.setResultFound(algoMsg, result.get());
        } else {
            dialog.setResultNotFound(algoMsg, "Order with Tracking ID '" + searchId + "' not found in your orders!");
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
        Op r = backend.changePassword(currentCustomerId, oldPass.get(), newPass.get());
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

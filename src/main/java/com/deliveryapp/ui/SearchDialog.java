package com.deliveryapp.ui;

import com.deliveryapp.graphics.JourneyPanel;
import com.deliveryapp.model.Order;
import com.deliveryapp.model.OrderEntry;
import com.deliveryapp.util.Fmt;
import com.deliveryapp.util.Text;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/**
 * Port of searchdialog.cpp. Search accepts the dialog, Close rejects it. The caller runs the
 * search and then calls exec() again to show the result in the same dialog, as the source does.
 * The Delivery Journey card under the result is an addition that only displays the found order.
 */
public final class SearchDialog extends DialogStage {
    private static final String RULE = "────────────"
            + "────────────────"
            + "────────";

    private final TextField trackingIdEdit = new TextField();
    private final TextArea resultBox = new TextArea();
    private final JourneyPanel journey = new JourneyPanel();

    public SearchDialog(String title, Window owner) {
        super(owner, title, 560, 460);

        Label icon = new Label("🔍");
        icon.setStyle("-fx-font-size: 28px;");
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("dialog-title");
        titleLabel.setStyle("-fx-font-size: 18px;");
        titleLabel.setWrapText(true);
        titleLabel.setAlignment(Pos.CENTER);
        titleLabel.setMaxWidth(Double.MAX_VALUE);
        Region divider = new Region();
        divider.getStyleClass().add("divider");

        trackingIdEdit.setPromptText("Enter tracking ID (e.g. A1234)");
        trackingIdEdit.setMinHeight(40);
        Label idLabel = new Label("Tracking ID:");
        idLabel.getStyleClass().add("form-label");
        HBox form = new HBox(12, idLabel, trackingIdEdit);
        form.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(trackingIdEdit, Priority.ALWAYS);

        resultBox.setEditable(false);
        resultBox.setMinHeight(160);
        resultBox.setPrefHeight(190);
        resultBox.setPromptText("Search results will appear here...");
        resultBox.getStyleClass().add("mono-box");

        Button searchButton = Widgets.button("🔍  Search", "btn-blue", "btn-field");
        searchButton.setStyle("-fx-font-size: 14px;");
        Button closeButton = Widgets.button("Close", "btn-light", "btn-field");
        closeButton.setStyle("-fx-font-size: 13px; -fx-font-weight: normal;");
        searchButton.setMaxWidth(Double.MAX_VALUE);
        closeButton.setMaxWidth(Double.MAX_VALUE);
        HBox buttons = new HBox(12, closeButton, searchButton);
        HBox.setHgrow(closeButton, Priority.ALWAYS);
        HBox.setHgrow(searchButton, Priority.ALWAYS);
        searchButton.setDefaultButton(true);

        Motion.setShown(journey, false);

        VBox card = new VBox(18, icon, titleLabel, divider, form, resultBox, journey, buttons);
        card.setAlignment(Pos.TOP_CENTER);
        card.getStyleClass().add("dialog-card");
        card.setPadding(new Insets(28, 32, 28, 32));

        ScrollPane scroll = new ScrollPane(card);
        scroll.setFitToWidth(true);
        scroll.setPadding(new Insets(20));
        scroll.setStyle("-fx-background: #F0F4F8; -fx-background-color: #F0F4F8;");

        setContent(scroll);
        searchButton.setOnAction(e -> accept());
        closeButton.setOnAction(e -> reject());
        stage.setOnShown(e -> journey.setActive(true));
        stage.setOnHidden(e -> journey.setActive(false));
    }

    public String trackingId() {
        return Text.trimmed(trackingIdEdit.getText());
    }

    public void setResultFound(String algorithmMessage, OrderEntry orderData) {
        Order o = orderData.order();
        StringBuilder t = new StringBuilder();
        t.append(algorithmMessage).append("\n\n");
        t.append("✅ ORDER FOUND!\n");
        t.append(RULE).append("\n");
        t.append("Tracking ID:    ").append(orderData.trackingId()).append("\n");
        t.append("From:           ").append(o.fromDetails).append("\n");
        t.append("To:             ").append(o.toDetails).append("\n");
        t.append("Status:         ").append(o.status).append("\n");
        t.append("Customer ID:    ").append(o.customerId).append("\n");
        t.append("Weight:         ").append(Fmt.qtFixed(o.weightKg, 2)).append(" KG\n");
        t.append("Charge:         BDT ").append(Fmt.qtFixed(o.deliveryCharge, 2)).append("\n");
        t.append("Deliveryman:    ")
                .append(o.assignedDeliverymanId.isEmpty() ? "Not Assigned" : o.assignedDeliverymanId).append("\n");
        t.append(RULE).append("\n");
        t.append("💳 PAYMENT\n");
        t.append("Method:         ").append(o.paymentMethod.isEmpty() ? "Not Selected" : o.paymentMethod).append("\n");
        t.append("Pay Status:     ").append(o.paymentStatus.isEmpty() ? "—" : o.paymentStatus).append("\n");
        if (!o.transactionId.isEmpty()) {
            t.append("Transaction ID: ").append(o.transactionId).append("\n");
        }
        if (!o.paymentMobile.isEmpty()) {
            t.append("Pay Mobile:     ").append(o.paymentMobile).append("\n");
        }
        resultBox.setText(t.toString());
        journey.showOrder(orderData.trackingId(), o.status);
        Motion.setShown(journey, true);
        stage.setHeight(Math.max(stage.getHeight(), 700));
    }

    public void setResultNotFound(String algorithmMessage, String userMessage) {
        resultBox.setText(algorithmMessage + "\n\n❌ " + userMessage);
        Motion.setShown(journey, false);
    }

    /** For UI smoke checks. */
    String resultText() {
        return resultBox.getText();
    }
}

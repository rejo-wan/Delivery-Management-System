package com.deliveryapp.ui;

import com.deliveryapp.model.CardDetails;
import com.deliveryapp.util.Text;
import com.deliveryapp.validation.Validators;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/** The "Select Payment Method" dialog opened by the Select Payment button (customerdashboard.cpp). */
final class PaymentDialog extends DialogStage {
    private final ComboBox<PaymentChoice> combo = new ComboBox<>();
    private final TextField txEdit = new TextField();
    private final TextField mobEdit = new TextField();
    private final CardForm card = new CardForm();

    PaymentDialog(String trackingId, Window owner) {
        super(owner, "Select Payment Method", 460, 560);

        Label title = new Label("💳  Payment Method for " + trackingId);
        title.setStyle("-fx-font-size: 15px; -fx-font-weight: 800; -fx-text-fill: #0F172A;");
        title.setWrapText(true);

        combo.getItems().addAll(PaymentChoice.ALL);
        combo.getSelectionModel().selectFirst();
        combo.setMinHeight(36);
        combo.setMaxWidth(Double.MAX_VALUE);

        Label codInfo = new Label("ℹ  Cash will be collected by the Delivery Man on delivery.");
        codInfo.setWrapText(true);
        codInfo.setMaxWidth(Double.MAX_VALUE);
        codInfo.setStyle("-fx-font-size: 12px; -fx-text-fill: #374151; -fx-background-color: #F0FDF4;"
                + " -fx-padding: 8px; -fx-background-radius: 6px;");

        txEdit.setPromptText("Transaction ID");
        txEdit.setMinHeight(34);
        mobEdit.setPromptText("Mobile used for payment");
        mobEdit.setMinHeight(34);
        GridPane onlineForm = new GridPane();
        onlineForm.setHgap(12);
        onlineForm.setVgap(8);
        Label l1 = new Label("Transaction ID:");
        Label l2 = new Label("Payment Mobile:");
        onlineForm.add(l1, 0, 0);
        onlineForm.add(txEdit, 1, 0);
        onlineForm.add(l2, 0, 1);
        onlineForm.add(mobEdit, 1, 1);
        GridPane.setHgrow(txEdit, Priority.ALWAYS);
        GridPane.setHgrow(mobEdit, Priority.ALWAYS);
        VBox onlineFrame = new VBox(onlineForm);
        onlineFrame.setPadding(new Insets(10, 14, 10, 14));
        onlineFrame.setStyle("-fx-background-color: #EFF6FF; -fx-border-color: #BFDBFE; -fx-border-radius: 8px;"
                + " -fx-background-radius: 8px;");
        Motion.setShown(onlineFrame, false);

        card.name.setMinHeight(34);
        card.number.setMinHeight(34);
        card.expiry.setMinHeight(34);
        card.cvc.setMinHeight(34);
        HBox numberRow = new HBox(8, card.number, card.brand);
        numberRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(card.number, Priority.ALWAYS);
        HBox expiryRow = new HBox(10, card.expiry, card.cvc);
        HBox.setHgrow(card.expiry, Priority.ALWAYS);
        HBox.setHgrow(card.cvc, Priority.ALWAYS);
        Label testNote = new Label("Test mode: no real money is taken and real cards are declined. Use a test "
                + "card such as 4242 4242 4242 4242 (Visa) or 5555 5555 5555 4444 (Mastercard), with any future "
                + "expiry date and any 3-digit CVC.");
        testNote.setWrapText(true);
        testNote.setStyle("-fx-font-size: 11px; -fx-text-fill: #475569;");
        VBox cardFrame = new VBox(8, card.name, numberRow, expiryRow, testNote);
        cardFrame.setPadding(new Insets(10, 14, 10, 14));
        cardFrame.setStyle("-fx-background-color: #EFF6FF; -fx-border-color: #BFDBFE; -fx-border-radius: 8px;"
                + " -fx-background-radius: 8px;");
        Motion.setShown(cardFrame, false);

        Button confirm = Widgets.button("✔  Confirm Payment Method", "btn-green");
        confirm.setMinHeight(42);
        confirm.setMaxWidth(Double.MAX_VALUE);
        Button cancel = Widgets.button("Cancel", "btn-light");
        cancel.setMinHeight(42);
        cancel.setMaxWidth(Double.MAX_VALUE);
        cancel.setStyle("-fx-font-weight: normal;");
        HBox row = new HBox(10, cancel, confirm);
        HBox.setHgrow(confirm, Priority.ALWAYS);
        HBox.setHgrow(cancel, Priority.ALWAYS);

        VBox root = new VBox(14, title, combo, codInfo, onlineFrame, cardFrame, Widgets.spacer2(), row);
        root.setPadding(new Insets(24));
        root.setAlignment(Pos.TOP_LEFT);
        setContent(root);

        combo.valueProperty().addListener((o, a, b) -> {
            String v = b == null ? "COD" : b.value();
            boolean byCard = v.equals("Card");
            boolean online = !v.equals("COD") && !byCard;
            Motion.setShown(onlineFrame, online);
            Motion.setShown(cardFrame, byCard);
            Motion.setShown(codInfo, v.equals("COD"));
        });
        cancel.setOnAction(e -> reject());
        confirm.setOnAction(e -> {
            String method = combo.getValue().value();
            if (method.equals("Card")) {
                var cardProblem = card.problem();
                if (cardProblem.isPresent()) {
                    Dialogs.warning(window(), "Validation", cardProblem.get());
                    return;
                }
            } else if (!method.equals("COD")) {
                var problem = Validators.transactionId(txEdit.getText())
                        .or(() -> Validators.mobile("Payment mobile", mobEdit.getText()));
                if (problem.isPresent()) {
                    Dialogs.warning(window(), "Validation", problem.get());
                    return;
                }
            }
            accept();
        });
    }

    String method() {
        return combo.getValue().value();
    }

    /** The typed card; only meaningful when the method is "Card". */
    CardDetails cardDetails() {
        return card.details();
    }

    String transactionId() {
        return Text.trimmed(txEdit.getText());
    }

    String mobile() {
        return Validators.normalizeMobile(mobEdit.getText());
    }
}

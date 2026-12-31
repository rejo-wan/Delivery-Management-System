package com.deliveryapp.ui;

import com.deliveryapp.model.CardDetails;
import com.deliveryapp.model.Contact;
import com.deliveryapp.util.Fmt;
import com.deliveryapp.util.Text;
import com.deliveryapp.validation.Validators;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextFlow;
import javafx.stage.Window;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Port of placeorderdialog.cpp: sender and receiver, weight, live total and payment method. */
public final class PlaceOrderDialog extends DialogStage {
    private final double chargePerKg;
    private final double maxWeightKg;
    private final TextField senderName = line("Sender full name");
    private final TextField senderPhone = line("01XXXXXXXXX");
    private final TextField senderAddress = line("Pickup address: house, road, area, district");
    private final TextField receiverName = line("Receiver full name");
    private final TextField receiverPhone = line("01XXXXXXXXX");
    private final TextField receiverAddress = line("Delivery address: house, road, area, district");
    private final TextField weightEdit = new TextField("1");
    private final HBox weightBox = new HBox(10);
    private final Label totalLabel = new Label();
    private final ComboBox<PaymentChoice> paymentCombo = new ComboBox<>();
    private final TextField transactionEdit = new TextField();
    private final TextField mobileEdit = new TextField();
    private final CardForm cardForm = new CardForm();
    private final HBox cardRow = new HBox(10);
    private final TextFlow codInfo = new TextFlow();
    private final VBox onlinePage = new VBox(8);
    private final Label senderError = errorLine();
    private final Label receiverError = errorLine();
    private final Label weightError = errorLine();
    private final Label paymentError = errorLine();

    public PlaceOrderDialog(double chargePerKg, double maxWeightKg, Window owner) {
        super(owner, "Place New Order", window0()[0] + 16, window0()[1] + 39);
        this.chargePerKg = chargePerKg;
        this.maxWeightKg = maxWeightKg;

        javafx.scene.text.Text title = new javafx.scene.text.Text("Place New Order");
        title.getStyleClass().add("order-title");
        Label hint = new Label("Fill in sender, receiver and parcel details, and select a payment method.");
        hint.getStyleClass().add("order-hint");

        // weight: free text so that empty or wrong input is reported instead of silently replaced
        weightEdit.setAccessibleText("Product weight in KG");
        HBox.setHgrow(weightEdit, Priority.ALWAYS);
        Label unit = new Label("KG      Maximum: " + Validators.plain(maxWeightKg) + " KG");
        unit.getStyleClass().add("order-unit");
        unit.setMinWidth(Region.USE_PREF_SIZE);
        Button less = Widgets.button("\u2212", "order-step");
        Button more = Widgets.button("+", "order-step");
        less.setAccessibleText("Decrease weight");
        more.setAccessibleText("Increase weight");
        less.setOnAction(e -> stepWeight(-1));
        more.setOnAction(e -> stepWeight(1));
        weightBox.getChildren().addAll(weightEdit, unit, less, more);
        weightBox.setAlignment(Pos.CENTER_LEFT);
        weightBox.getStyleClass().add("order-weight-box");

        // total
        Label totalTitle = new Label("Total Charge:");
        totalTitle.getStyleClass().add("order-total-title");
        totalLabel.getStyleClass().add("order-total");
        updateTotal();
        weightEdit.textProperty().addListener((o, a, b) -> {
            updateTotal();
            checkWeight();
        });

        // payment
        Label payLbl = new Label("Select Payment Method", Icons.of(Icons.Id.CARD, 28));
        payLbl.getStyleClass().add("order-pill");
        payLbl.setGraphicTextGap(14);
        paymentCombo.getItems().addAll(PaymentChoice.ALL);
        paymentCombo.getSelectionModel().selectFirst();
        paymentCombo.getStyleClass().add("order-combo");

        javafx.scene.text.Text t1 = new javafx.scene.text.Text("Payment will remain ");
        javafx.scene.text.Text t2 = new javafx.scene.text.Text("Pending");
        t2.getStyleClass().add("order-pending");
        javafx.scene.text.Text t3 = new javafx.scene.text.Text(
                " until delivery. The Delivery Man will collect cash and update the status.");
        for (javafx.scene.text.Text t : new javafx.scene.text.Text[] {t1, t2, t3}) {
            t.getStyleClass().add("order-info-text");
        }
        Region info = Icons.of(Icons.Id.INFO, 26);
        info.getStyleClass().add("order-info-icon");
        info.setTranslateY(5);
        javafx.scene.text.Text gap = new javafx.scene.text.Text("   ");
        codInfo.getChildren().addAll(info, gap, t1, t2, t3);

        transactionEdit.setPromptText("e.g. TXN123456789");
        transactionEdit.getStyleClass().add("order-online-field");
        mobileEdit.setPromptText("01XXXXXXXXX");
        mobileEdit.getStyleClass().add("order-online-field");
        GridPane onlineForm = new GridPane();
        onlineForm.setHgap(12);
        addCell(onlineForm, 0, "Transaction ID:", transactionEdit);
        addCell(onlineForm, 2, "Payment Mobile:", mobileEdit);
        onlinePage.getChildren().add(onlineForm);
        Motion.setShown(onlinePage, false);

        // card: one row (name, number, expiry, CVC) in the same spot as the online form
        for (TextField f : new TextField[] {cardForm.name, cardForm.number, cardForm.expiry, cardForm.cvc}) {
            f.getStyleClass().add("order-online-field");
        }
        cardForm.name.setPrefWidth(330);
        cardForm.number.setPrefWidth(330);
        cardForm.expiry.setPrefWidth(110);
        cardForm.cvc.setPrefWidth(100);
        cardForm.brand.getStyleClass().add("order-online-label");
        cardRow.getChildren().addAll(cardForm.name, cardForm.number, cardForm.brand, cardForm.expiry, cardForm.cvc);
        cardRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(cardForm.name, Priority.ALWAYS);
        HBox.setHgrow(cardForm.number, Priority.ALWAYS);
        Motion.setShown(cardRow, false);

        paymentCombo.valueProperty().addListener((o, a, b) -> onPaymentMethodChanged(b == null ? "COD" : b.value()));
        watch(this::checkSender, senderName, senderPhone, senderAddress);
        watch(this::checkReceiver, receiverName, receiverPhone, receiverAddress);
        watch(this::checkPayment, transactionEdit, mobileEdit, cardForm.name, cardForm.number, cardForm.expiry, cardForm.cvc);

        Button placeButton = Widgets.iconButton("Place Order", Icons.Id.CHECK, 32, "order-btn", "order-place");
        Button cancelButton = Widgets.iconButton("Cancel", Icons.Id.CLOSE_CIRCLE, 36, "order-btn", "order-cancel");
        placeButton.setGraphicTextGap(22);
        cancelButton.setGraphicTextGap(22);

        // ---- layout on the design canvas (reference-image coordinates, title bar removed)
        Skin.Canvas canvas = new Skin.Canvas(DESIGN_W, DESIGN_H, "order_plate.jpg");
        Skin.Ambient ambient = new Skin.Ambient();

        Region card = Skin.place(new Region(), 38, 232, 1602, 660);
        card.getStyleClass().add("order-card");
        HBox titleBox = new HBox(title);
        titleBox.setAlignment(Pos.CENTER);
        Skin.place(titleBox, 536, 114, 600, 62);
        hint.setAlignment(Pos.CENTER);
        Skin.place(hint, 436, 171, 800, 32);

        Region totalCard = Skin.place(new Region(), 91, 510, 1493, 62);
        totalCard.getStyleClass().add("order-total-card");
        totalLabel.setAlignment(Pos.CENTER_RIGHT);

        Region payCard = Skin.place(new Region(), 91, 580, 1493, 198);
        payCard.getStyleClass().add("order-pay-card");
        for (Region r : new Region[] {card, totalCard, payCard}) {
            r.setCache(true); // static backgrounds: render their shadows once
        }
        codInfo.setMinWidth(1420);
        codInfo.setPrefWidth(1420);
        codInfo.relocate(130, 706);
        Skin.place(onlinePage, 128, 690, 1432, 42);

        Pane form = new Pane(
                tile(Icons.Id.PIN, "tile-blue", 88, 244), formLabel("Sender:", senderName, 160, 248, 50),
                Skin.place(senderName, 352, 248, 360, 50), Skin.place(senderPhone, 724, 248, 260, 50),
                Skin.place(senderAddress, 996, 248, 588, 50), Skin.place(senderError, 356, 299, 1228, 40),
                tile(Icons.Id.PIN, "tile-red", 88, 338), formLabel("Receiver:", receiverName, 160, 342, 50),
                Skin.place(receiverName, 352, 342, 360, 50), Skin.place(receiverPhone, 724, 342, 260, 50),
                Skin.place(receiverAddress, 996, 342, 588, 50), Skin.place(receiverError, 356, 393, 1228, 40),
                tile(Icons.Id.BAG, "tile-purple", 88, 432), formLabel("Product weight:", weightEdit, 160, 436, 50),
                Skin.place(weightBox, 352, 436, 1232, 50), Skin.place(weightError, 356, 487, 1228, 22),
                totalCard, tile(Icons.Id.MONEY_BAG, "tile-green", 104, 511),
                Skin.place(totalTitle, 181, 510, 260, 62), Skin.place(totalLabel, 450, 510, 1112, 62),
                payCard, Skin.place(payLbl, 113, 588, 390, 42), Skin.place(paymentCombo, 128, 636, 1432, 46),
                codInfo, onlinePage, Skin.place(cardRow, 128, 690, 1432, 42), Skin.place(paymentError, 130, 734, 1428, 40),
                Skin.place(cancelButton, 232, 797, 566, 74), Skin.place(placeButton, 826, 793, 758, 80));
        form.setPickOnBounds(false);

        ImageView parcel = Skin.art("order_parcel.png", 45, 810, 107, 88);
        ambient.floating(parcel, 8, 1.8);

        canvas.layer.getChildren().addAll(ambient.lights(DESIGN_W, 240), card, titleBox, hint, form, parcel);

        setContent(canvas);
        canvas.getStylesheets().add(Skin.stylesheet());
        canvas.getStyleClass().add("order");
        ambient.attach(stage);
        Skin.entrance(form, 60);

        placeButton.setOnAction(e -> {
            // run every check so that all problems are visible at once
            TextField[] firstBad = {null};
            for (TextField bad : new TextField[] {checkSender(), checkReceiver(), checkWeight(), checkPayment()}) {
                if (bad != null && firstBad[0] == null) {
                    firstBad[0] = bad;
                }
            }
            if (firstBad[0] != null) {
                firstBad[0].requestFocus();
                return;
            }
            accept();
        });
        cancelButton.setOnAction(e -> reject());
    }

    private static final double DESIGN_W = 1672;
    private static final double DESIGN_H = 909;

    private static double[] window0() {
        return Skin.fit(DESIGN_W, DESIGN_H, 1180);
    }

    private static StackPane tile(Icons.Id icon, String colorClass, double x, double y) {
        StackPane t = new StackPane(Icons.of(icon, 36));
        t.getStyleClass().addAll("order-tile", colorClass);
        t.setMouseTransparent(true);
        return Skin.place(t, x, y, 60, 60);
    }

    private static Label formLabel(String text, javafx.scene.Node field, double x, double y, double height) {
        Label l = new Label(text);
        l.getStyleClass().add("order-label");
        l.setLabelFor(field);
        return Skin.place(l, x, y, 190, height);
    }

    private static void addCell(GridPane grid, int column, String label, TextField field) {
        Label l = new Label(label);
        l.getStyleClass().add("order-online-label");
        l.setMinWidth(Region.USE_PREF_SIZE);
        l.setLabelFor(field);
        grid.add(l, column, 0);
        grid.add(field, column + 1, 0);
        GridPane.setHgrow(field, Priority.ALWAYS);
        field.setPrefWidth(500);
    }

    private static TextField line(String prompt) {
        TextField f = new TextField();
        f.setPromptText(prompt);
        f.setAccessibleText(prompt);
        f.getStyleClass().add("order-line");
        return f;
    }

    private static Label errorLine() {
        Label l = new Label();
        l.getStyleClass().add("field-error");
        l.setWrapText(true);
        l.setMouseTransparent(true);
        return l;
    }

    /** Re-checks a row when one of its fields loses focus, or on typing while it is marked wrong. */
    private static void watch(Runnable check, TextField... fields) {
        for (TextField f : fields) {
            f.focusedProperty().addListener((o, was, now) -> {
                if (!now && !f.getText().isEmpty()) {
                    check.run();
                }
            });
            f.textProperty().addListener((o, a, b) -> {
                if (f.getStyleClass().contains("invalid")) {
                    check.run();
                }
            });
        }
    }

    private static void mark(Node node, boolean invalid) {
        node.getStyleClass().remove("invalid");
        if (invalid) {
            node.getStyleClass().add("invalid");
        }
    }

    /**
     * Shows the problems of one row. On leaving a single field, untouched empty neighbours are not marked.
     * Returns the first wrong field, or null.
     */
    private TextField checkParty(String who, TextField name, TextField phone, TextField address, Label out) {
        TextField[] fields = {name, phone, address};
        List<Optional<String>> results = List.of(Validators.name(who + " name", name.getText()),
                Validators.mobile(who + " phone", phone.getText()),
                Validators.address(who + " address", address.getText()));
        List<String> messages = new ArrayList<>();
        TextField first = null;
        for (int i = 0; i < 3; i++) {
            mark(fields[i], results.get(i).isPresent());
            if (results.get(i).isPresent()) {
                messages.add(results.get(i).get());
                first = first == null ? fields[i] : first;
            }
        }
        out.setText(String.join("   ", messages));
        return first;
    }

    private TextField checkSender() {
        return checkParty("Sender", senderName, senderPhone, senderAddress, senderError);
    }

    private TextField checkReceiver() {
        return checkParty("Receiver", receiverName, receiverPhone, receiverAddress, receiverError);
    }

    private TextField checkWeight() {
        Optional<String> problem = Validators.weightText(weightEdit.getText(), maxWeightKg);
        mark(weightBox, problem.isPresent());
        weightError.setText(problem.orElse(""));
        return problem.isPresent() ? weightEdit : null;
    }

    private TextField checkPayment() {
        mark(transactionEdit, false);
        mark(mobileEdit, false);
        paymentError.setText("");
        for (TextField f : new TextField[] {cardForm.name, cardForm.number, cardForm.expiry, cardForm.cvc}) {
            mark(f, false);
        }
        if (paymentCombo.getValue().value().equals("COD")) {
            return null;
        }
        if (paymentCombo.getValue().value().equals("Card")) {
            Optional<String> problem = cardForm.problem();
            problem.ifPresent(paymentError::setText);
            if (problem.isEmpty()) {
                return null;
            }
            TextField bad = badCardField();
            mark(bad, true);
            return bad;
        }
        Optional<String> tx = Validators.transactionId(transactionEdit.getText());
        Optional<String> mobile = Validators.mobile("Payment mobile", mobileEdit.getText());
        mark(transactionEdit, tx.isPresent());
        mark(mobileEdit, mobile.isPresent());
        paymentError.setText((tx.orElse("") + "   " + mobile.orElse("")).strip());
        return tx.isPresent() ? transactionEdit : mobile.isPresent() ? mobileEdit : null;
    }

    /** The card field the first card problem belongs to (the same order the checks run in). */
    private TextField badCardField() {
        String message = cardForm.problem().orElse("");
        if (message.contains("name")) {
            return cardForm.name;
        }
        if (message.contains("expir") || message.contains("MM/YY") || message.contains("Check the expiry")) {
            return cardForm.expiry;
        }
        if (message.contains("CVC")) {
            return cardForm.cvc;
        }
        return cardForm.number;
    }

    private void stepWeight(int direction) {
        double current = Validators.parseDecimal(weightEdit.getText()).orElse(0.0);
        double next = current + direction;
        if (next <= 0) {
            return;
        }
        weightEdit.setText(Validators.plain(Math.min(next, maxWeightKg)));
    }

    private void onPaymentMethodChanged(String method) {
        boolean cod = method.equals("COD");
        boolean byCard = method.equals("Card");
        Motion.setShown(codInfo, cod);
        Motion.setShown(onlinePage, !cod && !byCard);
        Motion.setShown(cardRow, byCard);
        mark(transactionEdit, false);
        mark(mobileEdit, false);
        for (TextField f : new TextField[] {cardForm.name, cardForm.number, cardForm.expiry, cardForm.cvc}) {
            mark(f, false);
        }
        paymentError.setText("");
    }

    private void updateTotal() {
        String rate = "  (" + Fmt.qtFixed(chargePerKg, 3) + " TAKA/KG)";
        totalLabel.setText(Validators.weightText(weightEdit.getText(), maxWeightKg).isPresent()
                ? "\u2014 TAKA" + rate
                : Fmt.qtFixed(weightKg() * chargePerKg, 3) + " TAKA" + rate);
    }

    public Contact sender() {
        return contact(senderName, senderPhone, senderAddress);
    }

    public Contact receiver() {
        return contact(receiverName, receiverPhone, receiverAddress);
    }

    private static Contact contact(TextField name, TextField phone, TextField address) {
        return new Contact(Text.trimmed(name.getText()), Validators.normalizeMobile(phone.getText()),
                Text.trimmed(address.getText()));
    }

    /** The typed weight; 0 when the text is not a number. */
    public double weightKg() {
        return Validators.parseDecimal(weightEdit.getText()).orElse(0.0);
    }

    public String paymentMethod() {
        return paymentCombo.getValue().value();
    }

    public String transactionId() {
        return Text.trimmed(transactionEdit.getText());
    }

    /** The typed card; only meaningful when the method is "Card". */
    public CardDetails cardDetails() {
        return cardForm.details();
    }

    public String paymentMobile() {
        return Validators.normalizeMobile(mobileEdit.getText());
    }

    /** For UI smoke checks. */
    String totalText() {
        return totalLabel.getText();
    }
}

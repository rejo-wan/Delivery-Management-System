package com.deliveryapp.ui;

import com.deliveryapp.backend.PasswordResetService;
import com.deliveryapp.backend.Results.Op;
import com.deliveryapp.mail.MailConfig;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.FadeTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Forgot Password for every portal: email screen, code screen and new-password screen inside one animated
 * dialog. All rules live in {@link PasswordResetService}; hashing and mail run on a background thread.
 */
final class PasswordResetDialog extends DialogStage {
    private final PasswordResetService service;

    // screen A
    private final TextField emailEdit = new TextField();
    private final Button sendButton = button("Send OTP", Icons.Id.ARROW_FORWARD, "portal-primary");
    // screen B
    private final TextField codeEdit = new TextField();
    private final Label[] digits = new Label[6];
    private final Button verifyButton = button("Verify OTP", Icons.Id.SHIELD_CHECK, "portal-primary");
    private final Button resendButton = button("Resend OTP", Icons.Id.SYNC, "portal-green");
    private final Label expiryLabel = new Label();
    private final ProgressBar expiryBar = new ProgressBar(1);
    // screen C
    private final ComboBox<String> accountBox = new ComboBox<>();
    private final VBox accountRow = new VBox(4);
    private final PasswordField newHidden = new PasswordField();
    private final PasswordField confirmHidden = new PasswordField();
    private final TextField newShown = new TextField();
    private final TextField confirmShown = new TextField();
    private final CheckBox showPassword = new CheckBox("Show password");
    private final Button resetButton = button("Reset Password", Icons.Id.CHECK_CIRCLE, "portal-primary");

    private final Label[] status = new Label[4];
    private final HBox[] busyRows = new HBox[4];
    private final VBox[] pages = new VBox[4];
    private final StackPane[] stepDots = new StackPane[3];
    private final Region[] stepLines = new Region[2];
    private final List<Button> backButtons = new ArrayList<>();
    private final StackPane panel = new StackPane();
    private final Timeline clock = new Timeline(new KeyFrame(Duration.millis(250), e -> tick()));

    private int page;
    private boolean busy;
    private boolean needNewCode;
    private long resendAt;
    private long expiresAt;
    private String resetUserId;

    PasswordResetDialog(PasswordResetService service, String role, Window owner) {
        super(owner, "Forgot Password",
                AuthDialog.Look.of(role).window()[0] + 16, AuthDialog.Look.of(role).window()[1] + 39);
        this.service = service;
        build(AuthDialog.Look.of(role), role);
    }

    /** The account whose password was changed, or null. */
    String resetUserId() {
        return resetUserId;
    }

    // ---------------------------------------------------------------- construction

    private void build(AuthDialog.Look look, String role) {
        pages[0] = emailPage();
        pages[1] = codePage();
        pages[2] = passwordPage();
        pages[3] = donePage();
        for (int i = 0; i < pages.length; i++) {
            pages[i].setAlignment(Pos.TOP_CENTER);
            pages[i].getStyleClass().add("reset-page");
            Motion.setShown(pages[i], i == 0);
        }
        panel.getChildren().addAll(pages);
        panel.getStyleClass().add("reset-panel");

        Skin.Canvas canvas = new Skin.Canvas(1200, look.height(), look.key() + "_plate.jpg");
        Skin.Ambient ambient = new Skin.Ambient();
        SVGPath shape = new SVGPath();
        shape.setContent(look.cardPath());
        javafx.geometry.Bounds at = shape.getLayoutBounds();
        Region cardBack = Skin.place(new Region(), at.getMinX(), at.getMinY(), at.getWidth(), at.getHeight());
        cardBack.setShape(shape);
        cardBack.getStyleClass().add("portal-card");
        cardBack.setCache(true);
        double[] e = look.emblem();
        ImageView emblem = Skin.art(look.key() + "_emblem.png", e[0], e[1], e[2], e[3]);

        javafx.scene.text.Text first = new javafx.scene.text.Text("Forgot ");
        first.getStyleClass().add("portal-title");
        javafx.scene.text.Text second = new javafx.scene.text.Text("Password");
        second.getStyleClass().addAll("portal-title", "portal-title-accent");
        HBox title = new HBox(first, second);
        title.setAlignment(Pos.BASELINE_CENTER);
        Skin.place(title, 440, look.titleY(), 730, 80);
        String who = role.equals("deliveryman") ? "Delivery Man" : role.equals("admin") ? "Admin" : "Customer";
        Label hint = new Label(who + " account: reset with a one-time email code.");
        hint.getStyleClass().add("portal-hint");
        hint.setAlignment(Pos.CENTER);
        Skin.place(hint, 450, look.titleY() + 78, 710, 34);
        Region rule = Skin.place(new Region(), 640, look.titleY() + 124, 330, 4);
        rule.getStyleClass().add("portal-rule");

        HBox steps = steps();
        Skin.place(steps, 475, look.tabsY() - 6, 665, 50);
        Skin.place(panel, 475, look.tabsY() + 50, 665, look.tabsBottom() - look.tabsY() - 44);

        Pane content = new Pane(cardBack, emblem, title, hint, rule, steps, panel);
        content.setPickOnBounds(false);
        double[] p = look.pin();
        ImageView pin = Skin.art(look.key() + "_pin.png", p[0], p[1], p[2], p[3]);
        ambient.floating(pin, 10, 1.6);
        canvas.layer.getChildren().addAll(ambient.lights(1200, look.height()), content, pin);
        if (role.equals("deliveryman")) {
            // the delivery man artwork leaves this strip for the same footer the login screen shows
            content.getChildren().addAll(AuthDialog.featureBar(),
                    AuthDialog.footer("Delivery Management System", null, 720, 1203, 420));
        }

        setContent(canvas);
        canvas.getStylesheets().add(Skin.stylesheet());
        canvas.getStyleClass().addAll("portal", "portal-" + look.key());
        ambient.attach(stage);
        Skin.entrance(content, 0);

        clock.setCycleCount(Timeline.INDEFINITE);
        stage.setOnHiding(ev -> clock.stop());
        showStep(0);
        sendButton.setDefaultButton(true);
        javafx.application.Platform.runLater(emailEdit::requestFocus);
    }

    private HBox steps() {
        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER);
        String[] names = {"Email", "Verify", "New password"};
        for (int i = 0; i < 3; i++) {
            Label n = new Label(Integer.toString(i + 1));
            n.getStyleClass().add("reset-step-number");
            stepDots[i] = new StackPane(n);
            stepDots[i].getStyleClass().add("reset-step");
            stepDots[i].setMinSize(40, 40);
            stepDots[i].setMaxSize(40, 40);
            Label name = new Label(names[i]);
            name.getStyleClass().add("reset-step-name");
            name.setMinWidth(Region.USE_PREF_SIZE);
            row.getChildren().addAll(stepDots[i], name);
            if (i < 2) {
                stepLines[i] = new Region();
                stepLines[i].getStyleClass().add("reset-step-line");
                stepLines[i].setMinSize(56, 4);
                stepLines[i].setMaxSize(56, 4);
                row.getChildren().add(stepLines[i]);
            }
        }
        return row;
    }

    private VBox emailPage() {
        emailEdit.setPromptText("Your registered email address");
        emailEdit.setAccessibleText("Registered email");
        emailEdit.getStyleClass().addAll("portal-field", "reset-field");
        StackPane tile = new StackPane(Icons.of(Icons.Id.PERSON, 32));
        tile.getStyleClass().add("portal-field-icon");
        tile.setMinSize(68, 68);
        tile.setMaxSize(68, 68);
        tile.setMouseTransparent(true);
        StackPane field = new StackPane(emailEdit, tile);
        StackPane.setAlignment(tile, Pos.CENTER_LEFT);
        tile.setTranslateX(6);
        sendButton.setOnAction(e -> sendCode(false));
        return new VBox(16, text("Enter the email address registered to your account.\n"
                + "We will email you a 6-digit code."), field, feedback(0), Widgets.spacer2(), sendButton, back());
    }

    private VBox codePage() {
        HBox boxes = new HBox(12);
        boxes.setAlignment(Pos.CENTER);
        for (int i = 0; i < 6; i++) {
            digits[i] = new Label();
            digits[i].getStyleClass().add("reset-digit");
            digits[i].setMinSize(74, 82);
            digits[i].setMaxSize(74, 82);
            digits[i].setAlignment(Pos.CENTER);
            boxes.getChildren().add(digits[i]);
        }
        // one real (invisible) field receives typing and pasting; the six boxes only display it
        codeEdit.setOpacity(0);
        codeEdit.setAccessibleText("Six digit code");
        codeEdit.setTextFormatter(new TextFormatter<String>(change -> {
            if (!change.isContentChange()) {
                return change;
            }
            String cleaned = change.getText().replaceAll("[^0-9]", "");
            int room = 6 - (change.getControlText().length() - (change.getRangeEnd() - change.getRangeStart()));
            if (cleaned.length() > room) {
                cleaned = cleaned.substring(0, Math.max(0, room));
            }
            change.setText(cleaned);
            int caret = change.getRangeStart() + cleaned.length();
            change.selectRange(caret, caret);
            return change;
        }));
        StackPane input = new StackPane(codeEdit, boxes);
        input.setMinHeight(86);
        boxes.setCursor(Cursor.TEXT);
        boxes.setOnMouseClicked(e -> {
            codeEdit.requestFocus();
            codeEdit.end();
        });
        codeEdit.textProperty().addListener((o, a, b) -> paintDigits());
        codeEdit.focusedProperty().addListener((o, a, b) -> paintDigits());
        paintDigits();

        expiryLabel.getStyleClass().add("reset-expiry");
        expiryBar.getStyleClass().add("reset-bar");
        expiryBar.setPrefWidth(420);
        VBox expiry = new VBox(6, expiryBar, expiryLabel);
        expiry.setAlignment(Pos.CENTER);

        verifyButton.setOnAction(e -> verifyCode());
        resendButton.setOnAction(e -> sendCode(true));
        return new VBox(10, text("Type the 6-digit code from the email."), input, expiry, feedback(1),
                Widgets.spacer2(), verifyButton, resendButton, back());
    }

    private VBox passwordPage() {
        accountBox.getStyleClass().add("order-combo");
        accountBox.setMaxWidth(Double.MAX_VALUE);
        Label which = new Label("This email has more than one account. Choose the User ID:");
        which.getStyleClass().add("reset-note");
        accountRow.getChildren().addAll(which, accountBox);

        newShown.textProperty().bindBidirectional(newHidden.textProperty());
        confirmShown.textProperty().bindBidirectional(confirmHidden.textProperty());
        newHidden.setPromptText("New password");
        newShown.setPromptText("New password");
        confirmHidden.setPromptText("Confirm password");
        confirmShown.setPromptText("Confirm password");
        for (TextField f : new TextField[] {newHidden, newShown, confirmHidden, confirmShown}) {
            f.getStyleClass().addAll("portal-field", "reset-field", "reset-password");
            f.setAccessibleText(f.getPromptText());
        }
        for (TextField f : new TextField[] {newShown, confirmShown}) {
            f.visibleProperty().bind(showPassword.selectedProperty());
        }
        newHidden.visibleProperty().bind(showPassword.selectedProperty().not());
        confirmHidden.visibleProperty().bind(showPassword.selectedProperty().not());
        showPassword.getStyleClass().add("reset-check");

        Label rule = new Label("At least " + PasswordResetService.MIN_PASSWORD_LENGTH
                + " characters, with a letter and a number.");
        rule.getStyleClass().add("reset-note");
        resetButton.setOnAction(e -> changePassword());
        return new VBox(10, accountRow, new StackPane(newHidden, newShown),
                new StackPane(confirmHidden, confirmShown), showPassword, rule, feedback(2), Widgets.spacer2(),
                resetButton, back());
    }

    private VBox donePage() {
        StackPane tick = new StackPane(Icons.of(Icons.Id.CHECK, 70));
        tick.getStyleClass().add("reset-done");
        tick.setMinSize(130, 130);
        tick.setMaxSize(130, 130);
        Label heading = new Label("Password changed");
        heading.getStyleClass().add("reset-done-title");
        Button toLogin = button("Back to Login", Icons.Id.LOGIN, "portal-primary");
        toLogin.setOnAction(e -> accept());
        backButtons.add(toLogin);
        return new VBox(18, tick, heading, text("You can now log in with your new password."), feedback(3),
                Widgets.spacer2(), toLogin);
    }

    private static Button button(String text, Icons.Id icon, String style) {
        Button b = Widgets.iconButton(text, icon, 30, "portal-btn", style, "reset-btn");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setGraphicTextGap(16);
        return b;
    }

    private Button back() {
        Button b = Widgets.iconButton("Back to Login", Icons.Id.ARROW_BACK, 22, "portal-btn", "portal-back");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> reject());
        backButtons.add(b);
        return b;
    }

    private static Label text(String value) {
        Label l = new Label(value);
        l.getStyleClass().add("reset-text");
        l.setWrapText(true);
        l.setMinHeight(Region.USE_PREF_SIZE);
        return l;
    }

    /** Message line plus loading indicator of one screen. */
    private StackPane feedback(int index) {
        status[index] = new Label();
        status[index].setWrapText(true);
        status[index].getStyleClass().add("reset-status");
        status[index].setMaxWidth(590);
        Motion.setShown(status[index], false);
        ProgressIndicator spinner = new ProgressIndicator();
        spinner.setMinSize(36, 36);
        spinner.setMaxSize(36, 36);
        Label working = new Label();
        working.getStyleClass().add("reset-text");
        busyRows[index] = new HBox(14, spinner, working);
        busyRows[index].setAlignment(Pos.CENTER);
        Motion.setShown(busyRows[index], false);
        StackPane area = new StackPane(status[index], busyRows[index]);
        area.setMinHeight(62);
        return area;
    }

    // ---------------------------------------------------------------- behaviour

    private void message(String text, String kind) {
        Label l = status[page];
        l.getStyleClass().removeAll("reset-ok", "reset-error", "reset-info");
        l.getStyleClass().add("reset-" + kind);
        l.setText(text);
        Motion.setShown(l, !text.isEmpty());
        if (text.isEmpty() || !Skin.animationsOn()) {
            return;
        }
        Motion.reveal(l);
        if (kind.equals("error")) {
            TranslateTransition shake = new TranslateTransition(Duration.millis(55), l);
            shake.setFromX(-9);
            shake.setToX(9);
            shake.setCycleCount(6);
            shake.setAutoReverse(true);
            shake.setOnFinished(e -> l.setTranslateX(0));
            shake.play();
        }
    }

    private void setBusy(boolean value, String what) {
        busy = value;
        Motion.setShown(busyRows[page], value);
        if (value) {
            ((Label) busyRows[page].getChildren().get(1)).setText(what);
            Motion.setShown(status[page], false);
        }
        for (javafx.scene.Node n : new javafx.scene.Node[] {emailEdit, sendButton, codeEdit, verifyButton,
                newHidden, newShown, confirmHidden, confirmShown, accountBox, resetButton}) {
            n.setDisable(value);
        }
        tick();
    }

    /** Runs blocking work off the interface thread; the result is ignored if the dialog was closed. */
    private <T> void background(String what, Supplier<T> work, Consumer<T> done) {
        setBusy(true, what);
        Task<T> task = new Task<>() {
            @Override
            protected T call() {
                return work.get();
            }
        };
        task.setOnSucceeded(e -> {
            if (stage.isShowing()) {
                setBusy(false, "");
                done.accept(task.getValue());
            }
        });
        task.setOnFailed(e -> {
            if (stage.isShowing()) {
                setBusy(false, "");
                message("Something went wrong. Please try again.", "error");
            }
        });
        Thread thread = new Thread(task, "password-reset");
        thread.setDaemon(true);
        thread.start();
    }

    private void sendCode(boolean resend) {
        if (busy) {
            return;
        }
        String address = emailEdit.getText();
        background("Sending the code…", () -> resend ? service.resend() : service.requestCode(address), r -> {
            boolean setupMissing = r.message().equals(MailConfig.SETUP_HELP);
            String shown = setupMissing ? "Email is not set up on this computer." : r.message();
            if (r.ok()) {
                expiresAt = r.expiresAtMillis();
                resendAt = System.currentTimeMillis() + r.resendInSeconds() * 1000;
                needNewCode = false;
                codeEdit.clear();
                if (page != 1) {
                    show(1);
                }
                message(shown, "ok");
                clock.play();
                codeEdit.requestFocus();
            } else {
                if (r.resendInSeconds() > 0 && page == 1) {
                    resendAt = System.currentTimeMillis() + r.resendInSeconds() * 1000;
                }
                message(shown, "error");
                if (setupMissing) {
                    Dialogs.warning(window(), "Email setup required", r.message());
                }
            }
        });
    }

    private void verifyCode() {
        if (busy) {
            return;
        }
        String code = codeEdit.getText();
        background("Checking the code…", () -> service.verify(code), v -> {
            if (v.ok()) {
                clock.stop();
                accountBox.getItems().setAll(v.accounts());
                accountBox.getSelectionModel().selectFirst();
                Motion.setShown(accountRow, v.accounts().size() > 1);
                show(2);
                message(v.message(), "ok");
                (showPassword.isSelected() ? newShown : newHidden).requestFocus();
            } else {
                needNewCode = v.needNewCode();
                codeEdit.clear();
                message(v.message(), "error");
                tick();
                codeEdit.requestFocus();
            }
        });
    }

    private void changePassword() {
        if (busy) {
            return;
        }
        String user = accountBox.getValue();
        String password = newHidden.getText();
        String confirmation = confirmHidden.getText();
        var problem = PasswordResetService.passwordProblem(password, confirmation);
        if (problem.isPresent()) {
            message(problem.get(), "error");
            return;
        }
        background("Saving your new password…", () -> service.resetPassword(user, password, confirmation),
                (Op r) -> {
                    if (r.ok()) {
                        resetUserId = user;
                        newHidden.clear();
                        confirmHidden.clear();
                        show(3);
                        message(r.message(), "ok");
                    } else {
                        message(r.message(), "error");
                    }
                });
    }

    private void show(int next) {
        Motion.setShown(pages[page], false);
        page = next;
        VBox p = pages[next];
        Motion.setShown(p, true);
        showStep(Math.min(next, 3));
        sendButton.setDefaultButton(next == 0);
        verifyButton.setDefaultButton(next == 1);
        resetButton.setDefaultButton(next == 2);
        if (Skin.animationsOn()) {
            FadeTransition f = new FadeTransition(Duration.millis(320), p);
            f.setFromValue(0);
            f.setToValue(1);
            TranslateTransition t = new TranslateTransition(Duration.millis(320), p);
            t.setFromX(80);
            t.setToX(0);
            t.setInterpolator(Interpolator.EASE_OUT);
            new ParallelTransition(f, t).play();
        }
    }

    private void showStep(int current) {
        for (int i = 0; i < 3; i++) {
            stepDots[i].getStyleClass().removeAll("active", "done");
            if (i < current) {
                stepDots[i].getStyleClass().add("done");
            } else if (i == current) {
                stepDots[i].getStyleClass().add("active");
                if (Skin.animationsOn()) {
                    ScaleTransition pulse = new ScaleTransition(Duration.millis(260), stepDots[i]);
                    pulse.setFromX(0.7);
                    pulse.setFromY(0.7);
                    pulse.setToX(1);
                    pulse.setToY(1);
                    pulse.play();
                }
            }
            if (i < 2) {
                stepLines[i].getStyleClass().remove("done");
                if (i < current) {
                    stepLines[i].getStyleClass().add("done");
                }
            }
        }
    }

    private void paintDigits() {
        String value = codeEdit.getText();
        for (int i = 0; i < 6; i++) {
            digits[i].setText(i < value.length() ? value.substring(i, i + 1) : "");
            digits[i].getStyleClass().remove("active");
            if (codeEdit.isFocused() && i == Math.min(value.length(), 5)) {
                digits[i].getStyleClass().add("active");
            }
        }
    }

    /** Updates the 60-second resend countdown and the expiry information. */
    private void tick() {
        long now = System.currentTimeMillis();
        long wait = Math.max(0, (resendAt - now + 999) / 1000);
        resendButton.setText(wait > 0 ? "Resend OTP in " + wait + "s" : "Resend OTP");
        resendButton.setDisable(busy || wait > 0);
        long left = Math.max(0, (expiresAt - now + 999) / 1000);
        expiryBar.setProgress(Math.min(1.0, left / 300.0));
        expiryLabel.setText(left > 0
                ? String.format("Code expires in %d:%02d (valid for 5 minutes)", left / 60, left % 60)
                : "Code expired. Request a new one.");
        verifyButton.setDisable(busy || needNewCode || left == 0);
    }
}

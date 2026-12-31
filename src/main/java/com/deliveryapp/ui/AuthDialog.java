package com.deliveryapp.ui;

import com.deliveryapp.backend.DeliveryBackend;
import com.deliveryapp.backend.PasswordResetService;
import com.deliveryapp.backend.Results.Op;
import com.deliveryapp.model.User;
import com.deliveryapp.util.Text;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.stage.Window;

import java.util.LinkedHashMap;
import java.util.Map;

/** Port of authdialog.cpp: role-specific Login / Sign Up dialog with Forgot Password by email code. */
public final class AuthDialog extends DialogStage {
    private final DeliveryBackend backend;
    private final String role;
    private String currentUserId = "";
    private boolean loginSucceeded;

    private final TabPane tabs = new TabPane();
    private final TextField loginUserIdEdit = new TextField();
    private final PasswordField loginPasswordEdit = new PasswordField();
    private final TextField signupNameEdit = new TextField();
    private final TextField signupUserIdEdit = new TextField();
    private final PasswordField signupPasswordEdit = new PasswordField();
    private final TextField signupMobileEdit = new TextField();
    private final TextField signupEmailEdit = new TextField();
    private final TextField signupAddressEdit = new TextField();
    private final TextField signupNidEdit = new TextField();
    private Button loginButton;
    private Button signupButton;
    /** Signup inputs and their error lines, keyed like {@code DeliveryBackend.validateSignup}. */
    private final Map<String, TextField> signupFields = new LinkedHashMap<>();
    private final Map<String, Label> signupErrors = new LinkedHashMap<>();
    private ScrollPane signupScroll;

    public AuthDialog(DeliveryBackend backend, String role, Window owner) {
        super(owner, prettyRole(role) + " — Login / Sign Up",
                Look.of(role).window()[0] + 16, Look.of(role).window()[1] + 39);
        this.backend = backend;
        this.role = role;
        buildUi();
    }

    private static String prettyRole(String role) {
        String r = role.equals("deliveryman") ? "Delivery Man" : role;
        return r.substring(0, 1).toUpperCase() + r.substring(1);
    }

    /** Per-role artwork and geometry, in the pixel coordinates of the reference image (title bar removed). */
    record Look(String key, double height, String cardPath, double[] pin, double[] emblem,
                        double titleY, double tabsY, double tabsBottom) {
        static Look of(String role) {
            return switch (role) {
                case "admin" -> new Look("admin", 1249,
                        "M448 268 L468 213 L520 183 L640 176 L760 170 L885 176 L945 193 L1005 218 L1100 210 "
                                + "L1150 226 L1170 268 L1170 1108 L1140 1143 L1080 1158 L520 1166 L460 1143 L428 1098 Z",
                        new double[] {975, 23, 125, 140}, new double[] {750, 176, 145, 152}, 322, 480, 1088);
                case "deliveryman" -> new Look("dm", 1260,
                        "M425 278 L445 233 L500 203 L620 193 L690 138 L760 113 L850 113 L920 138 L970 183 "
                                + "L1100 198 L1150 223 L1175 273 L1175 1008 L1150 1043 L1095 1056 L500 1056 "
                                + "L445 1043 L420 1003 Z",
                        new double[] {1015, 13, 105, 120}, new double[] {645, 126, 230, 160}, 274, 440, 1040);
                default -> new Look("customer", 1256,
                        "M445 244 L465 194 L520 162 L640 149 L690 114 L760 102 L860 104 L940 122 L995 164 "
                                + "L1100 176 L1150 199 L1170 244 L1170 1094 L1150 1132 L1105 1146 L515 1146 "
                                + "L465 1129 L445 1089 Z",
                        new double[] {1010, 14, 110, 155}, new double[] {650, 124, 255, 135}, 254, 420, 1062);
            };
        }

        double[] window() {
            return Skin.fit(1200, height, 800);
        }
    }

    public boolean didLoginSucceed() {
        return loginSucceeded;
    }

    public String loggedInUserId() {
        return currentUserId;
    }

    private void buildUi() {
        Look look = Look.of(role);

        // ---- Login tab
        loginUserIdEdit.setPromptText("Enter your User ID");
        loginPasswordEdit.setPromptText("Enter your password");
        loginUserIdEdit.setAccessibleText("User ID");
        loginPasswordEdit.setAccessibleText("Password");

        loginButton = Widgets.iconButton("Login", Icons.Id.LOGIN, 38, "portal-btn", "portal-primary");
        Button forgotButton = Widgets.iconButton("Forgot Password", Icons.Id.KEY, 36, "portal-btn", "portal-green");
        Button backButton = Widgets.iconButton("Back to Main Menu", Icons.Id.HOME, 24, "portal-btn", "portal-back");
        for (Button b : new Button[] {loginButton, forgotButton, backButton}) {
            b.setMaxWidth(Double.MAX_VALUE);
            b.setGraphicTextGap(18);
        }
        VBox loginTab = new VBox(18, iconField(loginUserIdEdit, Icons.Id.PERSON),
                iconField(loginPasswordEdit, Icons.Id.LOCK), loginButton, orDivider(), forgotButton, backButton);
        loginTab.getStyleClass().add("portal-page");

        // ---- Sign Up tab
        signupEmailEdit.setPromptText("example@email.com");
        signupNameEdit.setPromptText("Full name");
        signupUserIdEdit.setPromptText("Choose a unique ID");
        signupPasswordEdit.setPromptText("Create a password");
        signupMobileEdit.setPromptText("01XXXXXXXXX");
        signupAddressEdit.setPromptText("House, road, area, district");
        signupNidEdit.setPromptText("10, 13 or 17 digits");
        GridPane signupForm = form(6);
        int row = 0;
        addRow(signupForm, row++, "name", "Name:", signupNameEdit);
        addRow(signupForm, row++, "userId", "User ID:", signupUserIdEdit);
        addRow(signupForm, row++, "password", "Password:", signupPasswordEdit);
        addRow(signupForm, row++, "mobile", "Mobile:", signupMobileEdit);
        addRow(signupForm, row++, "email", "Email:", signupEmailEdit);
        if (!role.equals("admin")) {
            addRow(signupForm, row++, "address", "Address:", signupAddressEdit);
        }
        if (role.equals("deliveryman")) {
            addRow(signupForm, row++, "nid", "NID Number:", signupNidEdit);
        }
        signupForm.setPadding(new Insets(4, 8, 4, 0)); // room for the focus glow
        signupScroll = new ScrollPane(signupForm);
        signupScroll.setFitToWidth(true);
        signupScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        signupScroll.getStyleClass().add("signup-scroll");
        VBox.setVgrow(signupScroll, Priority.ALWAYS);
        signupButton = Widgets.iconButton("Create Account", Icons.Id.CHECK_CIRCLE, 32, "portal-btn", "portal-green");
        signupButton.setMaxWidth(Double.MAX_VALUE);
        VBox signupTab = new VBox(14, signupScroll, signupButton);
        signupTab.getStyleClass().addAll("portal-page", "portal-signup");

        Tab loginTabItem = new Tab("  Login  ", loginTab);
        Tab signupTabItem = new Tab("  Sign Up  ", signupTab);
        loginTabItem.setGraphic(Icons.of(Icons.Id.PEOPLE, 34));
        signupTabItem.setGraphic(Icons.of(Icons.Id.EDIT, 28));
        loginTabItem.setClosable(false);
        signupTabItem.setClosable(false);
        tabs.getTabs().addAll(loginTabItem, signupTabItem);

        if (role.equals("admin") && backend.hasAdmin()) {
            // Source replaces the Sign Up page with a notice and disables the tab.
            signupTabItem.setContent(blockedNotice());
            signupTabItem.setDisable(true);
            signupTabItem.setTooltip(new Tooltip("Admin account already exists."));
        }

        assemble(look);

        loginButton.setDefaultButton(true);
        tabs.getSelectionModel().selectedIndexProperty().addListener((o, a, b) -> {
            boolean signup = b.intValue() == 1;
            loginButton.setDefaultButton(!signup);
            signupButton.setDefaultButton(signup);
        });

        loginButton.setOnAction(e -> handleLogin());
        forgotButton.setOnAction(e -> handleForgotPassword());
        backButton.setOnAction(e -> reject());
        signupButton.setOnAction(e -> handleSignup());
    }

    /** Artwork, card, heading, tabs and footer on the scalable design canvas. */
    private void assemble(Look look) {
        Skin.Canvas canvas = new Skin.Canvas(1200, look.height(), look.key() + "_plate.jpg");
        Skin.Ambient ambient = new Skin.Ambient();

        SVGPath shape = new SVGPath();
        shape.setContent(look.cardPath());
        javafx.geometry.Bounds at = shape.getLayoutBounds();
        Region cardBack = Skin.place(new Region(), at.getMinX(), at.getMinY(), at.getWidth(), at.getHeight());
        cardBack.setShape(shape);
        cardBack.getStyleClass().add("portal-card");
        cardBack.setCache(true); // the large shadow is rendered once, not on every animation frame

        double[] e = look.emblem();
        ImageView emblem = Skin.art(look.key() + "_emblem.png", e[0], e[1], e[2], e[3]);

        javafx.scene.text.Text first = new javafx.scene.text.Text(prettyRole(role) + " ");
        first.getStyleClass().add("portal-title");
        javafx.scene.text.Text second = new javafx.scene.text.Text("Portal");
        second.getStyleClass().addAll("portal-title", "portal-title-accent");
        HBox title = new HBox(first, second);
        title.setAlignment(Pos.BASELINE_CENTER);
        Skin.place(title, 440, look.titleY(), 730, 80);

        Label hint = new Label("Login with your credentials, or create a new account.");
        hint.getStyleClass().add("portal-hint");
        hint.setAlignment(Pos.CENTER);
        Skin.place(hint, 450, look.titleY() + 78, 710, 34);
        Region rule = Skin.place(new Region(), 640, look.titleY() + 124, 330, 4);
        rule.getStyleClass().add("portal-rule");

        tabs.getStyleClass().add("portal-tabs");
        Skin.place(tabs, 475, look.tabsY(), 665, look.tabsBottom() - look.tabsY());

        Pane content = new Pane(cardBack, emblem, title, hint, rule, tabs);
        content.setPickOnBounds(false);

        double[] p = look.pin();
        ImageView pin = Skin.art(look.key() + "_pin.png", p[0], p[1], p[2], p[3]);
        ambient.floating(pin, 10, 1.6);

        canvas.layer.getChildren().addAll(ambient.lights(1200, look.height()), content, pin);
        if (look.key().equals("dm")) {
            content.getChildren().add(featureBar());
            content.getChildren().add(footer("Delivery Management System", null, 720, 1203, 420));
        } else {
            double y = look.key().equals("admin") ? 1097 : 1075;
            content.getChildren().add(footer("Secure & Reliable Delivery Management System",
                    Icons.Id.SHIELD_CHECK, 490, y, 635));
        }

        setContent(canvas);
        canvas.getStylesheets().add(Skin.stylesheet());
        canvas.getStyleClass().addAll("portal", "portal-" + look.key());
        ambient.attach(stage);
        Skin.entrance(content, 0);
    }

    /** Input with a blue icon tile in front of it; the field itself is the unchanged control. */
    private static StackPane iconField(TextField field, Icons.Id icon) {
        field.getStyleClass().add("portal-field");
        StackPane tile = new StackPane(Icons.of(icon, 36));
        tile.getStyleClass().add("portal-field-icon");
        tile.setMinSize(72, 72);
        tile.setMaxSize(72, 72);
        tile.setMouseTransparent(true);
        StackPane box = new StackPane(field, tile);
        StackPane.setAlignment(tile, Pos.CENTER_LEFT);
        StackPane.setMargin(tile, new Insets(0, 0, 0, 6));
        return box;
    }

    private static HBox orDivider() {
        Label or = new Label("OR");
        or.getStyleClass().add("portal-or");
        HBox row = new HBox(14, line(), or, line());
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static Region line() {
        Region r = new Region();
        r.getStyleClass().add("portal-line");
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    static HBox footer(String text, Icons.Id icon, double x, double y, double width) {
        Label l = new Label(text);
        l.getStyleClass().add("portal-footer");
        l.setMinWidth(Region.USE_PREF_SIZE);
        if (icon != null) {
            l.setGraphic(Icons.of(icon, 40));
            l.setGraphicTextGap(16);
        }
        HBox row = new HBox(14, line(), l, line());
        row.setAlignment(Pos.CENTER);
        return Skin.place(row, x, y, width, 52);
    }

    /** The three informational highlights of the Delivery Man portal (labels only, not buttons). */
    static HBox featureBar() {
        HBox bar = new HBox(feature(Icons.Id.SHIELD_CHECK, "Secure Access"), separator(),
                feature(Icons.Id.STOPWATCH, "On-Time Delivery"), separator(),
                feature(Icons.Id.HANDSHAKE, "Be a Part\nof Our Team"));
        bar.setAlignment(Pos.CENTER);
        bar.getStyleClass().add("portal-features");
        return Skin.place(bar, 48, 1066, 745, 134);
    }

    private static VBox feature(Icons.Id icon, String text) {
        Label l = new Label(text);
        l.getStyleClass().add("portal-feature");
        VBox v = new VBox(8, Icons.of(icon, 50), l);
        v.setAlignment(Pos.CENTER);
        v.setPrefWidth(245);
        return v;
    }

    private static Region separator() {
        Region r = new Region();
        r.getStyleClass().add("portal-separator");
        r.setMinSize(2, 86);
        r.setMaxSize(2, 86);
        return r;
    }

    private static GridPane form(double vgap) {
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(vgap);
        return g;
    }

    private void addRow(GridPane g, int row, String key, String label, TextField field) {
        Label l = new Label(label);
        l.getStyleClass().add("form-label");
        l.setMinHeight(50);
        GridPane.setHalignment(l, HPos.RIGHT);
        GridPane.setValignment(l, javafx.geometry.VPos.TOP);
        Label error = new Label();
        error.getStyleClass().add("field-error");
        error.setWrapText(true);
        error.setMaxWidth(450);
        error.setMinHeight(Region.USE_PREF_SIZE);
        Motion.setShown(error, false);
        VBox cell = new VBox(3, field, error);
        g.add(l, 0, row);
        g.add(cell, 1, row);
        GridPane.setHgrow(cell, Priority.ALWAYS);
        signupFields.put(key, field);
        signupErrors.put(key, error);
        // check a field when the user leaves it; stop complaining as soon as it is edited
        field.focusedProperty().addListener((o, was, now) -> {
            if (!now && !field.getText().isEmpty()) {
                showError(key, backend.validateSignup(formUser()).get(key));
            }
        });
        field.textProperty().addListener((o, a, b) -> showError(key, null));
    }

    private void showError(String key, String message) {
        Label error = signupErrors.get(key);
        if (error == null) {
            return;
        }
        error.setText(message == null ? "" : message);
        Motion.setShown(error, message != null);
        TextField field = signupFields.get(key);
        field.getStyleClass().remove("invalid");
        if (message != null) {
            field.getStyleClass().add("invalid");
        }
    }

    private VBox blockedNotice() {
        Label warningIcon = new Label("⚠");
        warningIcon.setStyle("-fx-font-size: 36px;");
        Label warningTitle = new Label("Admin Account Already Exists");
        warningTitle.setStyle("-fx-font-size: 15px; -fx-font-weight: 800; -fx-text-fill: #B45309;");
        Label warningMsg = new Label("An admin account has already been registered in this system.\n\n"
                + "Only one admin is allowed.\n\n"
                + "If you need to create a new admin account, please contact the developer:");
        warningMsg.setWrapText(true);
        warningMsg.setAlignment(Pos.CENTER);
        warningMsg.setStyle("-fx-font-size: 13px; -fx-text-fill: #374151; -fx-text-alignment: center;");
        Label emailLabel = new Label("rajowan310226@gmail.com");
        emailLabel.setAlignment(Pos.CENTER);
        emailLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #2563EB;"
                + " -fx-background-color: #EFF6FF; -fx-background-radius: 8px; -fx-padding: 8px 14px;"
                + " -fx-border-color: #BFDBFE; -fx-border-width: 1.5px; -fx-border-radius: 8px;");
        VBox notice = new VBox(10, warningIcon, warningTitle, warningMsg, emailLabel);
        notice.setAlignment(Pos.CENTER);
        notice.setPadding(new Insets(16));
        notice.setStyle("-fx-background-color: #FFFBEB; -fx-border-color: #FDE68A; -fx-border-width: 1.5px;"
                + " -fx-border-radius: 10px; -fx-background-radius: 10px;");
        VBox outer = new VBox(14, notice);
        outer.setPadding(new Insets(24, 16, 16, 16));
        return outer;
    }

    // ------------------------------------------------------------------ handlers

    void handleLogin() {
        String userId = Text.trimmed(loginUserIdEdit.getText());
        String password = loginPasswordEdit.getText(); // password is never trimmed
        if (backend.login(userId, password, role)) {
            loginSucceeded = true;
            currentUserId = userId;
            Dialogs.info(window(), "Success", "Login successful.");
            accept();
        } else {
            Dialogs.warning(window(), "Error", "Invalid user ID, password, or role.");
        }
    }

    private User formUser() {
        User u = new User();
        u.role = role;
        u.name = Text.trimmed(signupNameEdit.getText());
        u.userId = Text.trimmed(signupUserIdEdit.getText());
        u.password = signupPasswordEdit.getText();
        u.mobile = Text.trimmed(signupMobileEdit.getText());
        u.email = Text.trimmed(signupEmailEdit.getText());
        u.address = Text.trimmed(signupAddressEdit.getText());
        u.nid = Text.trimmed(signupNidEdit.getText());
        return u;
    }

    void handleSignup() {
        User u = formUser();
        Map<String, String> errors = backend.validateSignup(u);
        signupFields.keySet().forEach(key -> showError(key, errors.get(key)));
        if (!errors.isEmpty()) {
            String first = signupFields.keySet().stream().filter(errors::containsKey).findFirst().orElse(null);
            if (first != null) {
                TextField field = signupFields.get(first);
                field.requestFocus();
                // scroll the first problem into view
                double height = signupScroll.getContent().getBoundsInLocal().getHeight();
                double y = field.getParent().getBoundsInParent().getMinY();
                double room = height - signupScroll.getViewportBounds().getHeight();
                signupScroll.setVvalue(room <= 0 ? 0 : Math.min(1, y / room));
            }
            Dialogs.warning(window(), "Please correct the form", String.join("\n", errors.values()));
            return;
        }
        Op result = backend.createUser(u);
        if (result.ok()) {
            Dialogs.info(window(), "Success", result.message());
            loginUserIdEdit.setText(u.userId);
            tabs.getSelectionModel().select(0);
        } else {
            Dialogs.warning(window(), "Error", result.message());
        }
    }

    /** Forgot Password: email, one-time code and new password (see {@link PasswordResetDialog}). */
    void handleForgotPassword() {
        PasswordResetDialog dialog = new PasswordResetDialog(new PasswordResetService(backend, role), role,
                window());
        dialog.exec();
        if (dialog.resetUserId() != null) {
            loginUserIdEdit.setText(dialog.resetUserId());
            loginPasswordEdit.clear();
        }
    }
}

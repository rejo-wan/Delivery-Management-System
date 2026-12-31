package com.deliveryapp.ui;

import com.deliveryapp.graphics.AnimGroup;
import com.deliveryapp.graphics.CityBackdrop;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.QuadCurve;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.scene.text.TextFlow;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Role-selection screen (port of MainWindow::buildLandingPage) with the redesigned look. The three role
 * cards are ordinary buttons that call the same callback with the same role ids as before
 * ("admin", "customer", "deliveryman").
 */
public final class LandingView extends BorderPane implements Screen {
    /** Below this width the side artwork is dropped so the card keeps all of its space. */
    private static final double ART_MIN_WIDTH = 1000;

    private final AnimGroup anims = new AnimGroup();
    private final ImageView rider = Art.viewH("rider.png", 330);
    private final ImageView boxes = Art.viewH("boxes.png", 170);
    private final StackPane pin = new StackPane();
    private final VBox card = new VBox();
    private final StackPane hero;
    private final List<Node> roleCards = new ArrayList<>();
    private Animation entrance;
    private boolean played;

    public LandingView(Consumer<String> onRole) {
        getStyleClass().add("landing");

        // ---- top navigation bar
        ImageView logo = Art.viewH("logo_truck.png", 40);
        Region sep = new Region();
        sep.getStyleClass().add("header-sep");
        sep.setMinSize(1, 38);
        sep.setPrefSize(1, 38);
        sep.setMaxSize(1, 38);
        Text a = new Text("Delivery ");
        a.getStyleClass().add("nav-title");
        Text b = new Text("Management");
        b.getStyleClass().addAll("nav-title", "nav-title-accent");
        Text c = new Text(" System");
        c.getStyleClass().add("nav-title");
        Label tagline = new Label("Fast  •  Reliable  •  Trackable");
        tagline.getStyleClass().add("nav-tag");
        HBox navRow = new HBox(16, logo, sep, new TextFlow(a, b, c), Widgets.spacer(), tagline);
        navRow.setAlignment(Pos.CENTER_LEFT);
        navRow.setFillHeight(false);
        navRow.setPadding(new Insets(0, 36, 0, 32));
        StackPane nav = new StackPane(Decor.ribbons(), navRow);
        nav.getStyleClass().add("nav-bar");
        nav.setMinHeight(68);
        nav.setPrefHeight(68);
        nav.setMaxHeight(68);

        // ---- central card
        StackPane emblem = new StackPane(Art.viewH("logo_truck_dark.png", 54));
        emblem.getStyleClass().add("emblem");
        emblem.setMinSize(104, 104);
        emblem.setPrefSize(104, 104);
        emblem.setMaxSize(104, 104);

        Text t1 = new Text("Delivery ");
        t1.getStyleClass().add("hero-title");
        Text t2 = new Text("Management");
        t2.getStyleClass().addAll("hero-title", "hero-title-accent");
        Text t3 = new Text(" System");
        t3.getStyleClass().add("hero-title");
        TextFlow heroTitle = new TextFlow(t1, t2, t3);
        heroTitle.setTextAlignment(TextAlignment.CENTER);
        Label sub = new Label("Choose Your Role to Continue");
        sub.getStyleClass().add("hero-sub");
        Region divider = new Region();
        divider.getStyleClass().add("hero-divider");
        divider.setMinSize(46, 4);
        divider.setPrefSize(46, 4);
        divider.setMaxSize(46, 4);

        Button admin = roleCard("Admin", "Manage the system\nand operations", "role_admin.png", "role-admin", "admin", onRole);
        Button customer = roleCard("Customer", "Place orders and\ntrack deliveries", "role_customer.png", "role-customer", "customer", onRole);
        Button dm = roleCard("Delivery Man", "Deliver orders\nand update status", "role_dm.png", "role-dm", "deliveryman", onRole);
        roleCards.add(admin);
        roleCards.add(customer);
        roleCards.add(dm);
        HBox roles = new HBox(22, admin, customer, dm);
        roles.setAlignment(Pos.CENTER);
        for (Button r : new Button[] {admin, customer, dm}) {
            HBox.setHgrow(r, Priority.ALWAYS);
            r.setPrefWidth(10);
        }

        card.getChildren().addAll(emblem, heroTitle, sub, divider, roles);
        VBox.setMargin(heroTitle, new Insets(14, 0, 0, 0));
        VBox.setMargin(sub, new Insets(4, 0, 0, 0));
        VBox.setMargin(divider, new Insets(14, 0, 18, 0));
        card.setAlignment(Pos.TOP_CENTER);
        card.setPadding(new Insets(26, 34, 30, 34));
        card.setMinWidth(560);
        card.setMaxWidth(860);
        card.getStyleClass().add("hero-card");

        // ---- scene: backdrop + artwork + card
        CityBackdrop backdrop = new CityBackdrop(anims);
        buildPin();
        rider.setPreserveRatio(true);
        boxes.setPreserveRatio(true);
        StackPane.setAlignment(rider, Pos.BOTTOM_LEFT);
        StackPane.setMargin(rider, new Insets(0, 0, 16, 8));
        StackPane.setAlignment(boxes, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(boxes, new Insets(0, 14, 22, 0));
        StackPane.setAlignment(pin, Pos.CENTER_RIGHT);
        StackPane.setMargin(pin, new Insets(0, 70, 150, 0));
        card.setMouseTransparent(false);
        StackPane cardHolder = new StackPane(card);
        cardHolder.setPadding(new Insets(14, 24, 14, 24));
        cardHolder.setPickOnBounds(false);
        hero = new StackPane(backdrop, rider, boxes, pin, cardHolder);
        hero.setAlignment(Pos.CENTER);
        hero.widthProperty().addListener((o, x, w) -> fitArt());
        hero.heightProperty().addListener((o, x, h) -> fitArt());
        card.widthProperty().addListener((o, x, w) -> fitArt());

        // ---- footer
        Label footerText = new Label("© 2026 Delivery Management System   |   Faster Delivery In a Reliable Way."
                + "   |   Developed by Rejowan");
        footerText.getStyleClass().add("footer-text");
        StackPane footer = new StackPane(footerText);
        footer.setAlignment(Pos.CENTER);
        footer.setMinHeight(46);
        footer.setPrefHeight(46);
        footer.setMaxHeight(46);
        footer.getStyleClass().add("footer");

        setTop(nav);
        setCenter(hero);
        setBottom(footer);

        // gentle idle motion for the artwork
        anims.add(floatAnimation(rider, 5, 2.6));
        anims.add(floatAnimation(boxes, 3, 3.4));
        anims.add(floatAnimation(pin, 7, 2.2));
    }

    private void buildPin() {
        Region ico = Icons.of(Icons.Id.PIN, 96);
        ico.getStyleClass().add("landing-pin");
        Circle dot = new Circle(11);
        dot.getStyleClass().add("landing-pin-dot");
        QuadCurve trail = new QuadCurve(0, 0, 40, -30, 90, 6);
        trail.getStyleClass().add("landing-pin-trail");
        trail.setTranslateY(6);
        trail.setTranslateX(40);
        StackPane.setAlignment(ico, Pos.TOP_CENTER);
        pin.getChildren().addAll(trail, ico);
        pin.setMaxSize(150, 130);
        pin.setMouseTransparent(true);
        pin.setPickOnBounds(false);
    }

    private static Animation floatAnimation(Node n, double amplitude, double seconds) {
        TranslateTransition t = new TranslateTransition(Duration.seconds(seconds), n);
        t.setFromY(0);
        t.setToY(-amplitude);
        t.setAutoReverse(true);
        t.setCycleCount(Animation.INDEFINITE);
        t.setInterpolator(Interpolator.EASE_BOTH);
        return t;
    }

    /** Sizes the side artwork to the space left and right of the card; hides it when there is no room. */
    private void fitArt() {
        double w = hero.getWidth();
        double h = hero.getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        double side = (w - Math.max(card.getWidth(), card.getMinWidth())) / 2;
        boolean show = w >= ART_MIN_WIDTH && side > 130;
        Motion.setShown(rider, show);
        Motion.setShown(boxes, show);
        Motion.setShown(pin, show && side > 170);
        if (show) {
            rider.setFitHeight(Math.min(h * 0.55, (side + 30) * 435.0 / 365.0));
            boxes.setFitWidth(Math.min(280, side * 0.95));
            boxes.setFitHeight(0);
        }
    }

    private static Button roleCard(String title, String desc, String icon, String cls, String role,
                                   Consumer<String> onRole) {
        Button b = new Button();
        b.getStyleClass().addAll("role-card", cls);
        b.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        b.setMnemonicParsing(false);
        b.setAccessibleText(title);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setMinWidth(0);

        ImageView img = Art.viewH(icon, 92);
        Label t = new Label(title);
        t.getStyleClass().add("role-title");
        Label d = new Label(desc);
        d.getStyleClass().add("role-desc");
        d.setTextAlignment(TextAlignment.CENTER);
        d.setAlignment(Pos.CENTER);
        d.setWrapText(true);
        StackPane arrow = new StackPane(Icons.of(Icons.Id.ARROW_FORWARD, 18));
        arrow.getStyleClass().add("role-arrow");
        arrow.setMinSize(46, 46);
        arrow.setPrefSize(46, 46);
        arrow.setMaxSize(46, 46);
        VBox box = new VBox(6, img, t, d, Widgets.spacer2(), arrow);
        box.setAlignment(Pos.TOP_CENTER);
        box.setMouseTransparent(true);
        b.setGraphic(box);
        b.setOnAction(e -> onRole.accept(role));
        Motion.lift(b);
        return b;
    }

    @Override
    public Node node() {
        return this;
    }

    @Override
    public void onShown() {
        anims.play();
        if (!played) {
            played = true;
            playEntrance();
        }
    }

    private void playEntrance() {
        List<Node> nodes = new ArrayList<>();
        nodes.add(card);
        nodes.addAll(roleCards);
        entrance = Motion.cascade(nodes);
    }

    @Override
    public void onHidden() {
        anims.pause();
    }
}

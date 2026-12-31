package com.deliveryapp.graphics;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

/**
 * "Delivery Journey" glass card: an animated 3D (or 2D) illustration plus a glowing progress line.
 * It is a read-only view of whatever status the backend currently reports for one order; it never
 * calls the backend itself and never changes a status. The mapping (Placed, Approved, Accepted,
 * In Transit, Delivered) is display-only: any other status string simply shows no highlighted step.
 */
public final class JourneyPanel extends VBox {
    public static final String[] STEP_NAMES =
            {"Order Placed", "Order Confirmed", "Preparing", "Out for Delivery", "Delivered"};
    public static final String[] STATUS_FOR_STEP = {"Placed", "Approved", "Accepted", "In Transit", "Delivered"};
    private static final String[] DESCRIPTIONS = {
            "Your order has been placed.",
            "Approved by the admin and waiting for a deliveryman.",
            "Accepted by a deliveryman who is preparing the package.",
            "On its way to the destination.",
            "The package has arrived."};

    private static final double SCENE_W = 380;
    private static final double SCENE_H = 150;
    private static final double MARGIN = 52;

    private final AnimGroup anims = new AnimGroup();
    private final JourneyScene scene = new JourneyScene(SCENE_W, SCENE_H);
    private final Label idChip = new Label();
    private final Label caption = new Label();
    private final Label note = new Label("Visual only – it mirrors the order’s current status.");
    private final Pane track = new Pane();
    private final Rectangle base = new Rectangle();
    private final Rectangle glow = new Rectangle();
    private final Circle[] nodes = new Circle[5];
    private final Text[] checks = new Text[5];
    private final Label[] labels = new Label[5];
    private final Circle[] halos = new Circle[5];
    private final Timeline[] haloAnim = new Timeline[5];
    private int stage = -1;
    private boolean laidOut;

    public JourneyPanel() {
        super(8);
        getStyleClass().add("journey-panel");
        setPadding(new Insets(14, 16, 14, 16));

        Label title = new Label("✨  Delivery Journey");
        title.getStyleClass().add("journey-title");
        idChip.getStyleClass().add("journey-chip");
        HBox head = new HBox(10, title, spacer(), idChip);
        head.setAlignment(Pos.CENTER_LEFT);

        StackPane sceneHolder = new StackPane(scene.node());
        sceneHolder.setMinSize(SCENE_W, SCENE_H);
        sceneHolder.setPrefSize(SCENE_W, SCENE_H);
        sceneHolder.setMaxSize(SCENE_W, SCENE_H);
        sceneHolder.getStyleClass().add("journey-stage");
        StackPane centered = new StackPane(sceneHolder);
        centered.setAlignment(Pos.CENTER);

        caption.getStyleClass().add("journey-caption");
        caption.setWrapText(true);
        caption.setTextAlignment(TextAlignment.CENTER);
        caption.setMaxWidth(Double.MAX_VALUE);
        caption.setAlignment(Pos.CENTER);
        note.getStyleClass().add("journey-note");
        note.setMaxWidth(Double.MAX_VALUE);
        note.setAlignment(Pos.CENTER);

        buildTrack();
        getChildren().addAll(head, centered, caption, track, note);
        setFillWidth(true);
        showEmpty();
    }

    private static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    private void buildTrack() {
        track.setMinHeight(66);
        track.setPrefHeight(66);
        base.setHeight(4);
        base.setArcHeight(4);
        base.setArcWidth(4);
        base.setFill(Color.web("#475569", 0.75));
        base.setY(18);
        glow.setHeight(4);
        glow.setArcHeight(4);
        glow.setArcWidth(4);
        glow.setY(18);
        glow.setFill(new LinearGradient(0, 0, 1, 0, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#38BDF8")), new Stop(1, Color.web("#818CF8"))));
        glow.setEffect(new DropShadow(14, Color.web("#38BDF8")));
        track.getChildren().addAll(base, glow);
        for (int i = 0; i < 5; i++) {
            halos[i] = new Circle(10, Color.TRANSPARENT);
            halos[i].setStroke(Color.web("#38BDF8"));
            halos[i].setStrokeWidth(2);
            halos[i].setVisible(false);
            nodes[i] = new Circle(10);
            checks[i] = new Text("✓");
            checks[i].setFill(Color.WHITE);
            checks[i].setStyle("-fx-font-weight: bold; -fx-font-size: 12px;");
            labels[i] = new Label(STEP_NAMES[i]);
            labels[i].getStyleClass().add("journey-step");
            labels[i].setWrapText(true);
            labels[i].setTextAlignment(TextAlignment.CENTER);
            labels[i].setAlignment(Pos.TOP_CENTER);
            labels[i].setPrefWidth(84);
            labels[i].setMinWidth(84);
            labels[i].setMaxWidth(84);
            track.getChildren().addAll(halos[i], nodes[i], checks[i], labels[i]);

            Timeline halo = new Timeline(
                    new KeyFrame(Duration.ZERO, new KeyValue(halos[i].scaleXProperty(), 1.0),
                            new KeyValue(halos[i].scaleYProperty(), 1.0), new KeyValue(halos[i].opacityProperty(), 0.9)),
                    new KeyFrame(Duration.millis(1400),
                            new KeyValue(halos[i].scaleXProperty(), 2.0, Interpolator.EASE_OUT),
                            new KeyValue(halos[i].scaleYProperty(), 2.0, Interpolator.EASE_OUT),
                            new KeyValue(halos[i].opacityProperty(), 0.0, Interpolator.EASE_OUT)));
            halo.setCycleCount(Animation.INDEFINITE);
            haloAnim[i] = halo;
        }
        track.widthProperty().addListener((o, a, b) -> layoutTrack(false));
    }

    private double stepX(int i) {
        double w = track.getWidth();
        return MARGIN + i * Math.max(0, (w - 2 * MARGIN)) / 4.0;
    }

    private void layoutTrack(boolean animate) {
        double w = track.getWidth();
        if (w <= 0) {
            return;
        }
        base.setX(stepX(0));
        base.setWidth(Math.max(0, stepX(4) - stepX(0)));
        glow.setX(stepX(0));
        for (int i = 0; i < 5; i++) {
            double x = stepX(i);
            nodes[i].setCenterX(x);
            nodes[i].setCenterY(20);
            halos[i].setCenterX(x);
            halos[i].setCenterY(20);
            checks[i].setX(x - checks[i].getLayoutBounds().getWidth() / 2);
            checks[i].setY(24.5);
            labels[i].setLayoutX(x - 42);
            labels[i].setLayoutY(36);
        }
        double target = stage >= 0 ? stepX(stage) - stepX(0) : 0;
        if (animate && laidOut) {
            Timeline t = new Timeline(new KeyFrame(Duration.millis(520),
                    new KeyValue(glow.widthProperty(), target, Interpolator.EASE_BOTH)));
            t.play();
        } else {
            glow.setWidth(target);
        }
        laidOut = true;
    }

    private void styleNodes() {
        for (int i = 0; i < 5; i++) {
            boolean done = stage >= 0 && i < stage;
            boolean current = stage >= 0 && i == stage;
            if (done || (current && stage == 4)) {
                nodes[i].setFill(Color.web("#10B981"));
                nodes[i].setStroke(Color.web("#6EE7B7"));
                nodes[i].setEffect(new DropShadow(10, Color.web("#10B981")));
                checks[i].setVisible(true);
            } else if (current) {
                nodes[i].setFill(Color.web("#2563EB"));
                nodes[i].setStroke(Color.web("#93C5FD"));
                nodes[i].setEffect(new DropShadow(12, Color.web("#38BDF8")));
                checks[i].setVisible(false);
            } else {
                nodes[i].setFill(Color.web("#1E293B"));
                nodes[i].setStroke(Color.web("#64748B"));
                nodes[i].setEffect(null);
                checks[i].setVisible(false);
            }
            nodes[i].setStrokeWidth(2);
            labels[i].getStyleClass().remove("journey-step-active");
            if (current) {
                labels[i].getStyleClass().add("journey-step-active");
            }
            boolean pulse = current && stage != 4;
            halos[i].setVisible(pulse);
            if (pulse) {
                anims.add(haloAnim[i]);
            } else {
                anims.remove(haloAnim[i]);
                halos[i].setOpacity(0);
            }
        }
    }

    /** Maps a backend status string to the step index (-1 when the status is not one of the five). */
    public static int stageFor(String status) {
        for (int i = 0; i < STATUS_FOR_STEP.length; i++) {
            if (STATUS_FOR_STEP[i].equals(status)) {
                return i;
            }
        }
        return -1;
    }

    /** Displays the given order's status. */
    public void showOrder(String trackingId, String status) {
        idChip.setText(trackingId == null ? "" : trackingId);
        idChip.setVisible(trackingId != null && !trackingId.isEmpty());
        idChip.setManaged(idChip.isVisible());
        apply(stageFor(status), status);
    }

    /** No order focused: neutral illustration and prompt text. */
    public void showEmpty() {
        idChip.setText("");
        idChip.setVisible(false);
        idChip.setManaged(false);
        caption.setText("Select an order to see its delivery journey.");
        apply(-1, null);
    }

    private void apply(int newStage, String rawStatus) {
        boolean changed = newStage != stage;
        stage = newStage;
        if (newStage >= 0) {
            caption.setText(STEP_NAMES[newStage] + " — " + DESCRIPTIONS[newStage]);
        } else if (rawStatus != null) {
            caption.setText("Status: " + rawStatus);
        }
        scene.showStage(newStage);
        styleNodes();
        layoutTrack(changed);
    }

    public int currentStage() {
        return stage;
    }

    public JourneyScene scene() {
        return scene;
    }

    public String captionText() {
        return caption.getText();
    }

    /** Starts or pauses the decorative animations (call with false whenever the panel is hidden). */
    public void setActive(boolean active) {
        if (active) {
            anims.play();
            scene.play();
        } else {
            anims.pause();
            scene.pause();
        }
    }
}

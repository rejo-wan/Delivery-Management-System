package com.deliveryapp.ui;

import com.deliveryapp.graphics.AnimGroup;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

/**
 * Horizontal progress tracker. It is a <b>read-only view</b>: the owner tells it which step the order's
 * real status corresponds to. Steps before it are "done", the step itself is "current" (pulsing ring),
 * later ones are "pending". Index -1 shows every step as pending.
 */
final class Stepper extends HBox {
    private static final double D = 38;

    private final StackPane[] circles;
    private final Label[] labels;
    private final Region[] lines;
    private final Icons.Id[] glyphs;
    private final Circle[] halos;
    private final AnimGroup anims = new AnimGroup();
    private int stage = -2;

    Stepper(String[] names, Icons.Id[] glyphs) {
        super(0);
        this.glyphs = glyphs;
        getStyleClass().add("stepper");
        setAlignment(Pos.TOP_CENTER);
        int n = names.length;
        circles = new StackPane[n];
        labels = new Label[n];
        halos = new Circle[n];
        lines = new Region[n - 1];
        for (int i = 0; i < n; i++) {
            Circle halo = new Circle(D / 2 + 3);
            halo.getStyleClass().add("step-halo");
            halo.setVisible(false);
            halo.setMouseTransparent(true);
            halos[i] = halo;
            StackPane c = new StackPane(halo);
            c.getStyleClass().add("step-circle");
            c.setMinSize(D, D);
            c.setPrefSize(D, D);
            c.setMaxSize(D, D);
            circles[i] = c;
            Label l = new Label(names[i]);
            l.getStyleClass().add("step-label");
            l.setWrapText(true);
            l.setAlignment(Pos.CENTER);
            l.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
            l.setMinWidth(78);
            l.setMaxWidth(110);
            labels[i] = l;
            VBox col = new VBox(7, c, l);
            col.setAlignment(Pos.TOP_CENTER);
            col.setMinWidth(78);
            getChildren().add(col);
            if (i < n - 1) {
                Region line = new Region();
                line.getStyleClass().add("step-line");
                line.setMinHeight(4);
                line.setPrefHeight(4);
                line.setMaxHeight(4);
                HBox.setHgrow(line, Priority.ALWAYS);
                HBox.setMargin(line, new javafx.geometry.Insets(D / 2 - 2, 0, 0, 0));
                lines[i] = line;
                getChildren().add(line);
            }
        }
        for (int i = 0; i < n; i++) {
            ScaleTransition st = new ScaleTransition(Duration.millis(1100), halos[i]);
            st.setFromX(0.82);
            st.setFromY(0.82);
            st.setToX(1.18);
            st.setToY(1.18);
            FadeTransition ft = new FadeTransition(Duration.millis(1100), halos[i]);
            ft.setFromValue(0.55);
            ft.setToValue(0.0);
            ParallelTransition pt = new ParallelTransition(st, ft);
            pt.setCycleCount(Animation.INDEFINITE);
            pt.setInterpolator(Interpolator.EASE_OUT);
            anims.add(pt);
        }
        setStage(-1);
    }

    /** Which step is current (-1 none). Display only. */
    void setStage(int index) {
        if (index == stage) {
            return;
        }
        stage = index;
        for (int i = 0; i < circles.length; i++) {
            boolean done = i < index;
            boolean current = i == index;
            StackPane c = circles[i];
            c.getStyleClass().removeAll("done", "current");
            if (done) {
                c.getStyleClass().add("done");
            } else if (current) {
                c.getStyleClass().add("current");
            }
            halos[i].setVisible(current);
            c.getChildren().setAll(halos[i], Icons.of(done ? Icons.Id.CHECK : glyphs[i], current ? 19 : 17));
            labels[i].getStyleClass().removeAll("done", "current");
            if (done) {
                labels[i].getStyleClass().add("done");
            } else if (current) {
                labels[i].getStyleClass().add("current");
            }
            if (i < lines.length) {
                lines[i].getStyleClass().remove("done");
                if (i < index) {
                    lines[i].getStyleClass().add("done");
                }
            }
        }
    }

    int stage() {
        return stage;
    }

    /** Starts/stops the pulsing ring (the owning screen calls this from onShown/onHidden). */
    void setActive(boolean on) {
        if (on) {
            anims.play();
        } else {
            anims.pause();
        }
    }
}

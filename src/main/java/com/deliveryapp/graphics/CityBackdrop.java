package com.deliveryapp.graphics;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.Group;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.Random;

/**
 * Soft illustrated city scene for the landing page: sky, three skyline layers, trees, a road with moving
 * lane dashes and drifting clouds. Static layers are painted once per size on a Canvas; only the clouds
 * and the lane dashes move (cheap node translations). Pure decoration, no input handling.
 */
public final class CityBackdrop extends Pane {
    private final Canvas canvas = new Canvas();
    private final Group clouds = new Group();
    private final Group dashes = new Group();
    private final DoubleProperty cloudPhase = new SimpleDoubleProperty();
    private final DoubleProperty roadPhase = new SimpleDoubleProperty();
    private double lastW = -1;
    private double lastH = -1;

    public CityBackdrop(AnimGroup anims) {
        getChildren().addAll(canvas, clouds, dashes);
        setMouseTransparent(true);
        for (int i = 0; i < 4; i++) {
            Group c = new Group();
            Color white = Color.web("#FFFFFF", 0.85);
            c.getChildren().addAll(new Ellipse(0, 0, 52, 16), new Ellipse(-26, 6, 30, 12), new Ellipse(30, 7, 34, 12),
                    new Ellipse(2, -10, 28, 14));
            for (javafx.scene.Node n : c.getChildren()) {
                ((Ellipse) n).setFill(white);
            }
            c.setOpacity(0.55 + 0.1 * (i % 3));
            clouds.getChildren().add(c);
        }
        Timeline cloudLoop = new Timeline(new KeyFrame(Duration.ZERO, new KeyValue(cloudPhase, 0.0)),
                new KeyFrame(Duration.seconds(90), new KeyValue(cloudPhase, 1.0, Interpolator.LINEAR)));
        cloudLoop.setCycleCount(Animation.INDEFINITE);
        cloudPhase.addListener((o, a, b) -> placeClouds());
        Timeline roadLoop = new Timeline(new KeyFrame(Duration.ZERO, new KeyValue(roadPhase, 0.0)),
                new KeyFrame(Duration.seconds(2.4), new KeyValue(roadPhase, 1.0, Interpolator.LINEAR)));
        roadLoop.setCycleCount(Animation.INDEFINITE);
        roadPhase.addListener((o, a, b) -> placeDashes());
        anims.add(cloudLoop);
        anims.add(roadLoop);
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        canvas.setWidth(w);
        canvas.setHeight(h);
        if (w != lastW || h != lastH) {
            lastW = w;
            lastH = h;
            paint(canvas.getGraphicsContext2D(), w, h);
            buildDashes(w, h);
            placeClouds();
        }
    }

    private double roadTop() {
        return lastH * 0.80;
    }

    private void paint(GraphicsContext g, double w, double h) {
        g.clearRect(0, 0, w, h);
        // sky
        g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#BCD9FF")), new Stop(0.55, Color.web("#DCEBFF")), new Stop(1, Color.web("#EEF5FF"))));
        g.fillRect(0, 0, w, h);
        g.setFill(new RadialGradient(0, 0, w * 0.5, h * 0.18, w * 0.55, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#FFFFFF", 0.75)), new Stop(1, Color.web("#FFFFFF", 0))));
        g.fillRect(0, 0, w, h);

        double ground = roadTop();
        buildings(g, w, ground, 7L, 0.55, Color.web("#A9C8F2", 0.55), 38, 70);
        buildings(g, w, ground, 11L, 0.42, Color.web("#8FB6EC", 0.62), 52, 90);
        buildings(g, w, ground, 23L, 0.30, Color.web("#78A4E4", 0.55), 64, 110);

        // grass strip + trees
        g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#B9E2B0")), new Stop(1, Color.web("#8FCB8A"))));
        g.fillRect(0, ground - 10, w, h * 0.06 + 10);
        Random r = new Random(5);
        for (double x = 10; x < w; x += 70 + r.nextInt(90)) {
            tree(g, x, ground - 6, 22 + r.nextInt(16));
        }

        // road
        double roadH = h - ground - h * 0.02;
        g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#7E8CAB")), new Stop(1, Color.web("#56637F"))));
        g.fillRect(0, ground + h * 0.04, w, h);
        g.setFill(Color.web("#FFFFFF", 0.35));
        g.fillRect(0, ground + h * 0.04, w, 3);
    }

    private void buildings(GraphicsContext g, double w, double ground, long seed, double maxFrac, Color base,
                           double minW, double maxW) {
        Random r = new Random(seed);
        double x = -20;
        while (x < w) {
            double bw = minW + r.nextDouble() * (maxW - minW);
            double bh = ground * (maxFrac * 0.45 + r.nextDouble() * maxFrac * 0.55);
            double y = ground - bh;
            g.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                    new Stop(0, base.deriveColor(0, 1, 1.12, 1)), new Stop(1, base)));
            g.fillRoundRect(x, y, bw, bh, 6, 6);
            g.setFill(Color.web("#FFFFFF", 0.32));
            for (double wy = y + 12; wy < ground - 14; wy += 16) {
                for (double wx = x + 8; wx < x + bw - 10; wx += 14) {
                    g.fillRect(wx, wy, 6, 8);
                }
            }
            x += bw + 6 + r.nextDouble() * 16;
        }
    }

    private void tree(GraphicsContext g, double x, double baseY, double rad) {
        g.setFill(Color.web("#6B4F3A", 0.8));
        g.fillRect(x - 2, baseY - rad * 0.5, 4, rad * 0.9);
        g.setFill(Color.web("#4CAF6E", 0.92));
        g.fillOval(x - rad, baseY - rad * 1.9, rad * 2, rad * 1.7);
        g.setFill(Color.web("#6CC686", 0.85));
        g.fillOval(x - rad * 0.7, baseY - rad * 2.1, rad * 1.1, rad);
    }

    private void buildDashes(double w, double h) {
        dashes.getChildren().clear();
        double y = roadTop() + (h - roadTop()) * 0.62;
        double period = 120;
        for (double x = -period; x < w + period; x += period) {
            Rectangle d = new Rectangle(64, 6, Color.web("#FFFFFF", 0.7));
            d.setArcWidth(6);
            d.setArcHeight(6);
            d.setLayoutX(x);
            d.setLayoutY(y);
            dashes.getChildren().add(d);
        }
        placeDashes();
    }

    private void placeDashes() {
        double period = 120;
        double shift = -roadPhase.get() * period;
        dashes.setTranslateX(shift);
    }

    private void placeClouds() {
        double w = Math.max(lastW, 1);
        int n = clouds.getChildren().size();
        for (int i = 0; i < n; i++) {
            double t = (cloudPhase.get() + (double) i / n) % 1.0;
            javafx.scene.Node c = clouds.getChildren().get(i);
            c.setLayoutX(-120 + t * (w + 240));
            c.setLayoutY(60 + (i % 3) * 38 + (i * 17) % 40);
        }
    }
}

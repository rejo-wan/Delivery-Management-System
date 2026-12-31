package com.deliveryapp.ui;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Scale;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Presentation helpers for the illustrated dialogs (login portals and Place New Order): a fixed-size
 * design canvas that scales with the window, bundled artwork, and light ambient animation. Nothing here
 * calls business code. Run with {@code -Ddelivery.animations=off} to disable the motion.
 */
final class Skin {
    private Skin() {
    }

    static boolean animationsOn() {
        return !"off".equalsIgnoreCase(System.getProperty("delivery.animations", "on"));
    }

    static String stylesheet() {
        return resource("/css/portal.css").toExternalForm();
    }

    private static URL resource(String path) {
        URL url = Skin.class.getResource(path);
        if (url == null) {
            throw new IllegalStateException("Missing resource " + path);
        }
        return url;
    }

    static Image image(String name) {
        return new Image(resource("/images/portal/" + name).toExternalForm());
    }

    /** Decorative picture placed at design coordinates; never takes mouse input. */
    static ImageView art(String name, double x, double y, double width, double height) {
        ImageView v = new ImageView(image(name));
        v.setSmooth(true);
        v.setFitWidth(width);
        v.setFitHeight(height);
        v.setMouseTransparent(true);
        v.relocate(x, y);
        return v;
    }

    /** Places a region at fixed design coordinates. */
    static <T extends Region> T place(T node, double x, double y, double width, double height) {
        node.setMinSize(width, height);
        node.setPrefSize(width, height);
        node.setMaxSize(width, height);
        node.relocate(x, y);
        return node;
    }

    /** Window content size that keeps the design's aspect ratio and fits on the primary screen. */
    static double[] fit(double designW, double designH, double preferredW) {
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        double k = Math.min(preferredW / designW,
                Math.min((screen.getWidth() - 40) / designW, (screen.getHeight() - 60) / designH));
        k = Math.max(k, 0.4);
        return new double[] {Math.floor(designW * k), Math.floor(designH * k)};
    }

    /** Keeps a dialog (title bar included) inside the visible screen after it is centred on its owner. */
    static void keepOnScreen(Stage stage) {
        Rectangle2D s = Screen.getPrimary().getVisualBounds();
        if (!s.contains(stage.getX() + 1, stage.getY() + 1)
                && Screen.getScreensForRectangle(stage.getX(), stage.getY(), 1, 1).size() > 0) {
            if (!Screen.getScreensForRectangle(stage.getX(), stage.getY(), 1, 1).get(0).equals(Screen.getPrimary())) {
                return; // on a secondary monitor: leave it where the platform put it
            }
        }
        stage.setX(Math.max(s.getMinX(), Math.min(stage.getX(), s.getMaxX() - stage.getWidth())));
        stage.setY(Math.max(s.getMinY(), Math.min(stage.getY(), s.getMaxY() - stage.getHeight())));
    }

    /**
     * A design canvas of fixed size, uniformly scaled and centred in whatever room the window gives it,
     * over a blurred copy of the same artwork. Everything on it stays proportional and unclipped.
     */
    static final class Canvas extends Region {
        final Pane layer = new Pane();
        private final double w;
        private final double h;
        private final Scale scale = new Scale(1, 1, 0, 0);
        private final ImageView backdrop;
        private final Rectangle clip = new Rectangle();

        Canvas(double w, double h, String plate) {
            this.w = w;
            this.h = h;
            // soft edge fill: a tiny copy of the artwork scaled up (no per-frame blur effect)
            backdrop = new ImageView(new Image(resource("/images/portal/" + plate).toExternalForm(),
                    48, 48, true, true));
            backdrop.setSmooth(true);
            backdrop.setManaged(false);
            layer.setManaged(false);
            layer.resize(w, h);
            layer.getTransforms().add(scale);
            layer.getChildren().add(art(plate, 0, 0, w, h));
            getChildren().addAll(backdrop, layer);
            setClip(clip);
        }

        @Override
        protected void layoutChildren() {
            double k = Math.min(getWidth() / w, getHeight() / h);
            scale.setX(k);
            scale.setY(k);
            layer.relocate((getWidth() - w * k) / 2, (getHeight() - h * k) / 2);
            double cover = Math.max(getWidth() / w, getHeight() / h) * 1.1;
            backdrop.setFitWidth(w * cover);
            backdrop.setFitHeight(h * cover);
            backdrop.relocate((getWidth() - w * cover) / 2, (getHeight() - h * cover) / 2);
            clip.setWidth(getWidth());
            clip.setHeight(getHeight());
        }

        @Override
        protected double computePrefWidth(double height) {
            return w / 2;
        }

        @Override
        protected double computePrefHeight(double width) {
            return h / 2;
        }
    }

    /** Looping animations of one dialog; they run only while its window is showing. */
    static final class Ambient {
        private final List<Animation> loops = new ArrayList<>();

        void attach(Stage stage) {
            stage.setOnShown(e -> {
                keepOnScreen(stage);
                if (animationsOn()) {
                    loops.forEach(Animation::play);
                }
            });
            stage.setOnHidden(e -> loops.forEach(Animation::stop));
        }

        /** Gentle up-and-down float for a decorative picture. */
        void floating(Node node, double distance, double seconds) {
            TranslateTransition t = new TranslateTransition(Duration.seconds(seconds), node);
            t.setByY(-distance);
            loop(t);
        }

        /** Soft drifting light spots and small particles, behind the form. */
        Pane lights(double w, double h) {
            Pane pane = new Pane();
            pane.setMouseTransparent(true);
            Random random = new Random(7);
            for (int i = 0; i < 3; i++) {
                Circle glow = new Circle(160, new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                        new Stop(0, Color.rgb(255, 255, 255, 0.28)), new Stop(1, Color.rgb(255, 255, 255, 0))));
                glow.setCenterX(w * (0.12 + 0.36 * i));
                glow.setCenterY(h * (i == 1 ? 0.12 : 0.75));
                TranslateTransition t = new TranslateTransition(Duration.seconds(9 + 2 * i), glow);
                t.setByX(i == 1 ? -90 : 70);
                t.setByY(i == 1 ? 40 : -60);
                loop(t);
                pane.getChildren().add(glow);
            }
            for (int i = 0; i < 16; i++) {
                Circle dot = new Circle(2 + random.nextDouble() * 3, Color.rgb(255, 255, 255, 0.75));
                dot.setCenterX(random.nextDouble() * w);
                dot.setCenterY(random.nextDouble() * h);
                TranslateTransition t = new TranslateTransition(Duration.seconds(5 + random.nextDouble() * 5), dot);
                t.setByY(-30 - random.nextDouble() * 40);
                loop(t);
                FadeTransition f = new FadeTransition(Duration.seconds(2.5 + random.nextDouble() * 3), dot);
                f.setFromValue(0.15);
                f.setToValue(0.9);
                loop(f);
                pane.getChildren().add(dot);
            }
            return pane;
        }

        private void loop(Animation a) {
            a.setAutoReverse(true);
            a.setCycleCount(Animation.INDEFINITE);
            if (a instanceof TranslateTransition t) {
                t.setInterpolator(Interpolator.EASE_BOTH);
            }
            loops.add(a);
        }
    }

    /** One-off entrance: fade, slight rise and scale-up. Input is accepted from the first frame. */
    static void entrance(Node node, double delayMillis) {
        if (!animationsOn()) {
            return;
        }
        node.setOpacity(0);
        FadeTransition f = new FadeTransition(Duration.millis(380), node);
        f.setToValue(1);
        TranslateTransition t = new TranslateTransition(Duration.millis(380), node);
        t.setFromY(18);
        t.setToY(0);
        t.setInterpolator(Interpolator.EASE_OUT);
        ScaleTransition s = new ScaleTransition(Duration.millis(380), node);
        s.setFromX(0.98);
        s.setFromY(0.98);
        s.setToX(1);
        s.setToY(1);
        ParallelTransition all = new ParallelTransition(f, t, s);
        all.setDelay(Duration.millis(delayMillis));
        all.setOnFinished(e -> node.setOpacity(1));
        all.play();
    }
}

package com.deliveryapp.graphics;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.RotateTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Point3D;
import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Polygon;
import javafx.util.Duration;

/**
 * Reusable decorative parcel scene. With SCENE3D support it is a depth-buffered {@link SubScene}
 * built from real Box geometry with {@link javafx.scene.paint.PhongMaterial}, lights and a
 * {@link PerspectiveCamera}; otherwise a flat 2D drawing is used so nothing depends on 3D hardware.
 * The scene is purely decorative: it has no handlers and never touches the backend.
 */
public final class ParcelScene {
    public enum Kind { HERO, ACCENT }

    private final AnimGroup anims = new AnimGroup();
    private final Node node;
    private final boolean is3d;

    public ParcelScene(double width, double height, Kind kind) {
        this.is3d = Graphics.is3dAvailable();
        this.node = is3d ? build3d(width, height, kind) : build2d(width, height, kind);
    }

    public Node node() {
        return node;
    }

    public boolean is3d() {
        return is3d;
    }

    public void play() {
        anims.play();
    }

    public void pause() {
        anims.pause();
    }

    // ------------------------------------------------------------------ 3D

    private Node build3d(double w, double h, Kind kind) {
        Group world = new Group();
        double big = kind == Kind.HERO ? 74 : 58;

        Group main = Shapes3D.parcel(big, Shapes3D.CARDBOARD, Shapes3D.BLUE);
        Group small = Shapes3D.parcel(big * 0.46, Shapes3D.CARDBOARD_DARK, Shapes3D.GREEN);
        small.setTranslateX(big * 0.95);
        small.setTranslateY(big * 0.32);
        small.setTranslateZ(-big * 0.1);

        Group cluster = new Group(main, small);
        cluster.setRotationAxis(new Point3D(0.25, 1, 0).normalize());
        world.getChildren().add(cluster);

        PerspectiveCamera cam = new PerspectiveCamera(true);
        cam.setFieldOfView(30);
        cam.setNearClip(1);
        cam.setFarClip(2000);
        cam.setTranslateZ(-(kind == Kind.HERO ? 330 : 300));
        AmbientLight ambient = new AmbientLight(Color.rgb(130, 130, 150));
        PointLight key = new PointLight(Color.WHITE);
        key.setTranslateX(-140);
        key.setTranslateY(-170);
        key.setTranslateZ(-220);
        PointLight fill = new PointLight(Color.rgb(120, 160, 255, 1));
        fill.setTranslateX(160);
        fill.setTranslateY(60);
        fill.setTranslateZ(-120);
        Group root = new Group(world, ambient, key, fill, cam);

        SubScene sub = new SubScene(root, w, h, true, SceneAntialiasing.BALANCED);
        sub.setCamera(cam);
        sub.setFill(Color.TRANSPARENT);
        sub.setMouseTransparent(true);

        RotateTransition spin = new RotateTransition(Duration.seconds(16), cluster);
        spin.setByAngle(360);
        spin.setInterpolator(Interpolator.LINEAR);
        spin.setCycleCount(Animation.INDEFINITE);
        anims.add(spin);

        TranslateTransition bob = new TranslateTransition(Duration.seconds(2.6), world);
        bob.setFromY(-7);
        bob.setToY(7);
        bob.setInterpolator(Interpolator.EASE_BOTH);
        bob.setAutoReverse(true);
        bob.setCycleCount(Animation.INDEFINITE);
        anims.add(bob);
        return sub;
    }

    // ------------------------------------------------------------------ 2D fallback

    private Node build2d(double w, double h, Kind kind) {
        double s = (kind == Kind.HERO ? 0.34 : 0.28) * Math.min(w, h * 1.1);
        Group cube = isometricCube(s);
        StackPane pane = new StackPane(cube);
        pane.setPrefSize(w, h);
        pane.setMinSize(w, h);
        pane.setMaxSize(w, h);
        pane.setMouseTransparent(true);

        TranslateTransition bob = new TranslateTransition(Duration.seconds(2.4), cube);
        bob.setFromY(-8);
        bob.setToY(8);
        bob.setInterpolator(Interpolator.EASE_BOTH);
        bob.setAutoReverse(true);
        bob.setCycleCount(Animation.INDEFINITE);
        anims.add(bob);
        RotateTransition wobble = new RotateTransition(Duration.seconds(3.2), cube);
        wobble.setFromAngle(-5);
        wobble.setToAngle(5);
        wobble.setInterpolator(Interpolator.EASE_BOTH);
        wobble.setAutoReverse(true);
        wobble.setCycleCount(Animation.INDEFINITE);
        anims.add(wobble);
        return pane;
    }

    /** Flat isometric cube drawn with polygons: top, left and right faces and a tape stripe on top. */
    static Group isometricCube(double s) {
        double a = s * 0.866;
        Polygon top = new Polygon(0, -s, a, -s / 2, 0, 0, -a, -s / 2);
        top.setFill(Color.web("#E0B27A"));
        Polygon left = new Polygon(-a, -s / 2, 0, 0, 0, s, -a, s / 2);
        left.setFill(Color.web("#C8935A"));
        Polygon right = new Polygon(a, -s / 2, 0, 0, 0, s, a, s / 2);
        right.setFill(Color.web("#A9743F"));
        // tape: u in [0.4, 0.6] across the top face, P(u,v) = (0,-s) + u*(a, s/2) + v*(-a, s/2)
        Polygon tape = new Polygon(
                topPoint(s, a, 0.4, 0)[0], topPoint(s, a, 0.4, 0)[1],
                topPoint(s, a, 0.6, 0)[0], topPoint(s, a, 0.6, 0)[1],
                topPoint(s, a, 0.6, 1)[0], topPoint(s, a, 0.6, 1)[1],
                topPoint(s, a, 0.4, 1)[0], topPoint(s, a, 0.4, 1)[1]);
        tape.setFill(Color.web("#F3E3C3"));
        Polygon label = new Polygon(-a * 0.78, s * 0.02, -a * 0.28, s * 0.27, -a * 0.28, s * 0.62, -a * 0.78, s * 0.37);
        label.setFill(Color.web("#F8FAFC"));
        return new Group(left, right, top, tape, label);
    }

    private static double[] topPoint(double s, double a, double u, double v) {
        return new double[] {a * u - a * v, -s + (s / 2) * u + (s / 2) * v};
    }
}

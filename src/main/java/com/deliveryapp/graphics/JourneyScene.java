package com.deliveryapp.graphics;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.RotateTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.geometry.Point3D;
import javafx.scene.AmbientLight;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.PerspectiveCamera;
import javafx.scene.PointLight;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Sphere;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.transform.Rotate;
import javafx.util.Duration;

import java.util.Random;

/**
 * Stage illustration for the order journey. Stage index: 0 Placed, 1 Confirmed (Approved),
 * 2 Preparing (Accepted), 3 Out for delivery (In Transit), 4 Delivered, -1 unknown status.
 * Uses real JavaFX 3D when available (depth-buffered SubScene, Box/Cylinder/Sphere geometry,
 * PhongMaterial, lights, PerspectiveCamera) and a 2D drawing otherwise.
 * The scene only displays a status; it never changes one.
 */
public final class JourneyScene {
    private final double width;
    private final double height;
    private final boolean is3d;
    private final AnimGroup anims = new AnimGroup();
    private final Node node;

    // 3D state
    private Group stageRoot;
    // 2D state
    private Pane flatRoot;

    private int stage = -2;
    private final Random random = new Random(7);

    public JourneyScene(double width, double height) {
        this.width = width;
        this.height = height;
        this.is3d = Graphics.is3dAvailable();
        this.node = is3d ? create3d() : create2d();
        showStage(-1);
    }

    public Node node() {
        return node;
    }

    public boolean is3d() {
        return is3d;
    }

    public int stage() {
        return stage;
    }

    public void play() {
        anims.play();
    }

    public void pause() {
        anims.pause();
    }

    /** Rebuilds the illustration for the given stage; old animations are stopped and discarded. */
    public void showStage(int newStage) {
        if (newStage == stage) {
            return;
        }
        stage = newStage;
        anims.clear();
        if (is3d) {
            stageRoot.getChildren().clear();
            buildStage3d(newStage);
        } else {
            flatRoot.getChildren().clear();
            buildStage2d(newStage);
        }
        if (anims.isRunning()) {
            anims.play();
        }
    }

    /** Exposes the 3D content for geometry checks in tests. */
    public Group stageRoot3d() {
        return stageRoot;
    }

    // =================================================================== 3D

    private Node create3d() {
        stageRoot = new Group();
        stageRoot.setRotationAxis(new Point3D(0.2, 1, 0).normalize());
        Group world = new Group(stageRoot);
        // slight downward tilt so the ground plane is visible
        world.getTransforms().add(new Rotate(14, Rotate.X_AXIS));

        PerspectiveCamera cam = new PerspectiveCamera(true);
        cam.setFieldOfView(30);
        cam.setNearClip(1);
        cam.setFarClip(3000);
        cam.setTranslateZ(-340);
        AmbientLight ambient = new AmbientLight(Color.rgb(125, 130, 150));
        PointLight key = new PointLight(Color.WHITE);
        key.setTranslateX(-150);
        key.setTranslateY(-190);
        key.setTranslateZ(-240);
        PointLight rim = new PointLight(Color.rgb(90, 140, 255));
        rim.setTranslateX(180);
        rim.setTranslateY(-60);
        rim.setTranslateZ(120);
        Group root = new Group(world, ambient, key, rim, cam);
        SubScene sub = new SubScene(root, width, height, true, SceneAntialiasing.BALANCED);
        sub.setCamera(cam);
        sub.setFill(Color.TRANSPARENT);
        sub.setMouseTransparent(true);
        return sub;
    }

    private void buildStage3d(int s) {
        switch (s) {
            case 0 -> placed3d();
            case 1 -> confirmed3d();
            case 2 -> preparing3d();
            case 3 -> outForDelivery3d();
            case 4 -> delivered3d();
            default -> idle3d();
        }
    }

    private void idle3d() {
        Group p = Shapes3D.parcel(46, Shapes3D.CARDBOARD, Shapes3D.BLUE);
        stageRoot.getChildren().add(p);
        RotateTransition rt = new RotateTransition(Duration.seconds(14), p);
        rt.setAxis(Rotate.Y_AXIS);
        rt.setByAngle(360);
        rt.setInterpolator(Interpolator.LINEAR);
        rt.setCycleCount(Animation.INDEFINITE);
        anims.add(rt);
    }

    /** Stage 0: shopping cart with a package dropping into it. */
    private void placed3d() {
        Color metal = Color.web("#94A3B8");
        Group cart = new Group();
        cart.getChildren().addAll(
                Shapes3D.boxAt(64, 4, 40, metal, 0, 12, 0),
                Shapes3D.boxAt(2, 18, 40, metal, -31, 3, 0),
                Shapes3D.boxAt(2, 18, 40, metal, 31, 3, 0),
                Shapes3D.boxAt(64, 18, 2, metal, 0, 3, 19),
                Shapes3D.boxAt(3, 40, 3, Color.web("#64748B"), -31, -17, 19),
                Shapes3D.boxAt(3, 40, 3, Color.web("#64748B"), 31, -17, 19),
                Shapes3D.boxAt(66, 3, 3, Color.web("#2563EB"), 0, -37, 19));
        double[][] wheels = {{-24, 18, -16}, {24, 18, -16}, {-24, 18, 16}, {24, 18, 16}};
        for (double[] w : wheels) {
            Group wheel = Shapes3D.wheel(5, 3, Color.web("#1E293B"));
            wheel.setTranslateX(w[0]);
            wheel.setTranslateY(w[1]);
            wheel.setTranslateZ(w[2]);
            cart.getChildren().add(wheel);
        }
        Group pkg = Shapes3D.parcel(24, Shapes3D.CARDBOARD, Shapes3D.BLUE);
        pkg.setTranslateY(-95);
        stageRoot.getChildren().addAll(cart, pkg);

        Timeline drop = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(pkg.translateYProperty(), -95)),
                new KeyFrame(Duration.millis(650), new KeyValue(pkg.translateYProperty(), 1.6, Interpolator.EASE_IN)),
                new KeyFrame(Duration.millis(820), new KeyValue(pkg.translateYProperty(), -9, Interpolator.EASE_OUT)),
                new KeyFrame(Duration.millis(990), new KeyValue(pkg.translateYProperty(), 1.6, Interpolator.EASE_IN)),
                new KeyFrame(Duration.millis(3400), new KeyValue(pkg.translateYProperty(), 1.6)),
                new KeyFrame(Duration.millis(3401), new KeyValue(pkg.translateYProperty(), -95)));
        drop.setCycleCount(Animation.INDEFINITE);
        anims.add(drop);

        TranslateTransition roll = new TranslateTransition(Duration.seconds(1.9), cart);
        roll.setFromX(-10);
        roll.setToX(10);
        roll.setInterpolator(Interpolator.EASE_BOTH);
        roll.setAutoReverse(true);
        roll.setCycleCount(Animation.INDEFINITE);
        anims.add(roll);
        // the package follows the cart horizontally so it keeps landing inside it
        TranslateTransition follow = new TranslateTransition(Duration.seconds(1.9), pkg);
        follow.setFromX(-10);
        follow.setToX(10);
        follow.setInterpolator(Interpolator.EASE_BOTH);
        follow.setAutoReverse(true);
        follow.setCycleCount(Animation.INDEFINITE);
        anims.add(follow);
    }

    /** Stage 1: parcel with a green confirmation check and an expanding glow ring. */
    private void confirmed3d() {
        Group pkg = Shapes3D.parcel(46, Shapes3D.CARDBOARD, Shapes3D.BLUE);
        pkg.setTranslateY(8);

        Group check = new Group(
                rotated(Shapes3D.box(13, 5, 5, Shapes3D.GREEN), -10, 5, 45),
                rotated(Shapes3D.box(30, 5, 5, Shapes3D.GREEN), 4, 0, -45));
        check.setTranslateY(-52);
        check.setScaleX(0.01);
        check.setScaleY(0.01);
        check.setScaleZ(0.01);

        PhongMaterial ringMat = new PhongMaterial(Color.rgb(16, 185, 129, 0.6));
        Cylinder ring = new Cylinder(40, 1, 40);
        ring.setMaterial(ringMat);
        ring.setTranslateY(26);
        PointLight glow = new PointLight(Color.rgb(16, 185, 129));
        glow.setTranslateY(-40);
        glow.setTranslateZ(-70);
        stageRoot.getChildren().addAll(ring, pkg, check, glow);

        RotateTransition spin = new RotateTransition(Duration.seconds(13), pkg);
        spin.setAxis(Rotate.Y_AXIS);
        spin.setByAngle(360);
        spin.setInterpolator(Interpolator.LINEAR);
        spin.setCycleCount(Animation.INDEFINITE);
        anims.add(spin);

        Timeline pulse = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(ring.scaleXProperty(), 0.6), new KeyValue(ring.scaleZProperty(), 0.6),
                        new KeyValue(ring.opacityProperty(), 0.85)),
                new KeyFrame(Duration.millis(1800),
                        new KeyValue(ring.scaleXProperty(), 2.3, Interpolator.EASE_OUT),
                        new KeyValue(ring.scaleZProperty(), 2.3, Interpolator.EASE_OUT),
                        new KeyValue(ring.opacityProperty(), 0.0, Interpolator.EASE_OUT)));
        pulse.setCycleCount(Animation.INDEFINITE);
        anims.add(pulse);

        Timeline pop = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(check.scaleXProperty(), 0.01),
                        new KeyValue(check.scaleYProperty(), 0.01), new KeyValue(check.scaleZProperty(), 0.01)),
                new KeyFrame(Duration.millis(380), new KeyValue(check.scaleXProperty(), 1.25, Interpolator.EASE_OUT),
                        new KeyValue(check.scaleYProperty(), 1.25, Interpolator.EASE_OUT),
                        new KeyValue(check.scaleZProperty(), 1.25, Interpolator.EASE_OUT)),
                new KeyFrame(Duration.millis(520), new KeyValue(check.scaleXProperty(), 1.0),
                        new KeyValue(check.scaleYProperty(), 1.0), new KeyValue(check.scaleZProperty(), 1.0)),
                new KeyFrame(Duration.millis(2600), new KeyValue(check.scaleXProperty(), 1.0),
                        new KeyValue(check.scaleYProperty(), 1.0), new KeyValue(check.scaleZProperty(), 1.0)),
                new KeyFrame(Duration.millis(2800), new KeyValue(check.scaleXProperty(), 0.01),
                        new KeyValue(check.scaleYProperty(), 0.01), new KeyValue(check.scaleZProperty(), 0.01)));
        pop.setCycleCount(Animation.INDEFINITE);
        anims.add(pop);
    }

    private static Box rotated(Box b, double x, double y, double angleZ) {
        b.setTranslateX(x);
        b.setTranslateY(y);
        b.setRotationAxis(Rotate.Z_AXIS);
        b.setRotate(angleZ);
        return b;
    }

    /** Stage 2: open box whose four flaps close, then a tape strip seals it. Loops. */
    private void preparing3d() {
        Color wall = Shapes3D.CARDBOARD;
        Group boxGroup = new Group(
                Shapes3D.boxAt(46, 3, 46, Shapes3D.CARDBOARD_DARK, 0, 14, 0),
                Shapes3D.boxAt(46, 22, 2, wall, 0, 3, -22),
                Shapes3D.boxAt(46, 22, 2, wall, 0, 3, 22),
                Shapes3D.boxAt(2, 22, 46, wall, -22, 3, 0),
                Shapes3D.boxAt(2, 22, 46, wall, 22, 3, 0),
                Shapes3D.boxAt(14, 10, 14, Color.web("#F59E0B"), 0, 8, 0));

        Color flapColor = Color.web("#D9A86C");
        Rotate front = new Rotate(100, Rotate.X_AXIS);
        Rotate back = new Rotate(-100, Rotate.X_AXIS);
        Rotate left = new Rotate(-100, Rotate.Z_AXIS);
        Rotate right = new Rotate(100, Rotate.Z_AXIS);
        Group fFront = flap(46, 22, 0, -8, -22, 0, 0, 11, front);
        Group fBack = flap(46, 22, 0, -8, 22, 0, 0, -11, back);
        Group fLeft = flap(22, 46, -22, -8, 0, 11, 0, 0, left);
        Group fRight = flap(22, 46, 22, -8, 0, -11, 0, 0, right);
        for (Group g : new Group[] {fFront, fBack, fLeft, fRight}) {
            ((Box) g.getChildren().get(0)).setMaterial(Shapes3D.mat(flapColor));
        }

        Box tape = Shapes3D.boxAt(56, 0.8, 9, Shapes3D.TAPE, 0, -9.4, 0);
        tape.setScaleX(0.01);
        stageRoot.getChildren().addAll(boxGroup, fFront, fBack, fLeft, fRight, tape);
        stageRoot.setTranslateY(4);

        Interpolator ease = Interpolator.EASE_BOTH;
        Timeline seal = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(front.angleProperty(), 100), new KeyValue(back.angleProperty(), -100),
                        new KeyValue(left.angleProperty(), -100), new KeyValue(right.angleProperty(), 100),
                        new KeyValue(tape.scaleXProperty(), 0.01)),
                new KeyFrame(Duration.millis(700),
                        new KeyValue(left.angleProperty(), 0, ease), new KeyValue(right.angleProperty(), 0, ease)),
                new KeyFrame(Duration.millis(1400),
                        new KeyValue(front.angleProperty(), 0, ease), new KeyValue(back.angleProperty(), 0, ease)),
                new KeyFrame(Duration.millis(1500), new KeyValue(tape.scaleXProperty(), 0.01)),
                new KeyFrame(Duration.millis(2300), new KeyValue(tape.scaleXProperty(), 1.0, Interpolator.EASE_OUT)),
                new KeyFrame(Duration.millis(3900),
                        new KeyValue(front.angleProperty(), 0), new KeyValue(back.angleProperty(), 0),
                        new KeyValue(left.angleProperty(), 0), new KeyValue(right.angleProperty(), 0),
                        new KeyValue(tape.scaleXProperty(), 1.0)),
                new KeyFrame(Duration.millis(4300),
                        new KeyValue(front.angleProperty(), 100, ease), new KeyValue(back.angleProperty(), -100, ease),
                        new KeyValue(left.angleProperty(), -100, ease), new KeyValue(right.angleProperty(), 100, ease),
                        new KeyValue(tape.scaleXProperty(), 0.01)));
        seal.setCycleCount(Animation.INDEFINITE);
        anims.add(seal);

        RotateTransition sway = new RotateTransition(Duration.seconds(6), stageRoot);
        sway.setAxis(Rotate.Y_AXIS);
        sway.setFromAngle(-22);
        sway.setToAngle(22);
        sway.setInterpolator(Interpolator.EASE_BOTH);
        sway.setAutoReverse(true);
        sway.setCycleCount(Animation.INDEFINITE);
        anims.add(sway);
    }

    /**
     * A flap hinged at (hx,hy,hz). Its box has the given X and Z size and its centre sits
     * (cx,cy,cz) away from the hinge, so rotating the hinge swings the flap open or shut.
     */
    private static Group flap(double sizeX, double sizeZ, double hx, double hy, double hz,
                              double cx, double cy, double cz, Rotate hinge) {
        Box b = new Box(sizeX, 1.6, sizeZ);
        b.setTranslateX(cx);
        b.setTranslateY(cy);
        b.setTranslateZ(cz);
        Group g = new Group(b);
        g.getTransforms().add(hinge);
        g.setTranslateX(hx);
        g.setTranslateY(hy);
        g.setTranslateZ(hz);
        return g;
    }

    /** Stage 3: delivery van on an animated road with parallax trees. */
    private void outForDelivery3d() {
        Box road = Shapes3D.boxAt(560, 2, 70, Color.web("#334155"), 0, 24, 0);
        Box curbNear = Shapes3D.boxAt(560, 2.4, 3, Color.web("#94A3B8"), 0, 23.8, -36.5);
        Box curbFar = Shapes3D.boxAt(560, 2.4, 3, Color.web("#94A3B8"), 0, 23.8, 36.5);
        Box grass = Shapes3D.boxAt(560, 1, 120, Color.web("#166534"), 0, 25.5, 85);

        Group dashes = new Group();
        for (int i = 0; i < 14; i++) {
            dashes.getChildren().add(Shapes3D.boxAt(18, 0.6, 3, Color.web("#F8FAFC"), -286 + i * 44, 22.8, 0));
        }
        Group trees = new Group();
        for (int i = 0; i < 8; i++) {
            Group tree = new Group(
                    Shapes3D.boxAt(4, 16, 4, Color.web("#78350F"), 0, 0, 0),
                    sphereAt(10, Color.web("#22C55E"), 0, -16, 0));
            tree.setTranslateX(-300 + i * 88);
            tree.setTranslateY(15);
            tree.setTranslateZ(62 + (i % 2) * 14);
            trees.getChildren().add(tree);
        }

        Group van = new Group();
        van.getChildren().addAll(
                Shapes3D.boxAt(54, 24, 28, Color.web("#F8FAFC"), -4, 0, 0),
                Shapes3D.boxAt(20, 17, 26, Color.web("#E2E8F0"), 33, 3.5, 0),
                Shapes3D.boxAt(0.8, 9, 20, Color.web("#7DD3FC"), 43.3, 0, 0),
                Shapes3D.boxAt(0.8, 4, 4, Color.web("#FDE047"), 43.3, 9, -9),
                Shapes3D.boxAt(0.8, 4, 4, Color.web("#FDE047"), 43.3, 9, 9),
                Shapes3D.boxAt(30, 8, 0.7, Shapes3D.BLUE, -8, -3, -14.4),
                Shapes3D.boxAt(54, 2.5, 29, Color.web("#2563EB"), -4, 10.5, 0));
        Group[] wheels = new Group[4];
        double[][] wp = {{-18, 15, -13}, {22, 15, -13}, {-18, 15, 13}, {22, 15, 13}};
        for (int i = 0; i < 4; i++) {
            wheels[i] = Shapes3D.wheel(7, 4, Color.web("#0F172A"));
            wheels[i].setTranslateX(wp[i][0]);
            wheels[i].setTranslateY(wp[i][1]);
            wheels[i].setTranslateZ(wp[i][2]);
            van.getChildren().add(wheels[i]);
        }
        van.setTranslateY(-2);
        stageRoot.getChildren().addAll(grass, road, curbNear, curbFar, dashes, trees, van);
        stageRoot.setRotate(-16);
        stageRoot.setTranslateY(-4);

        TranslateTransition dashMove = new TranslateTransition(Duration.millis(900), dashes);
        dashMove.setFromX(0);
        dashMove.setToX(-44);
        dashMove.setInterpolator(Interpolator.LINEAR);
        dashMove.setCycleCount(Animation.INDEFINITE);
        anims.add(dashMove);
        TranslateTransition treeMove = new TranslateTransition(Duration.millis(1800), trees);
        treeMove.setFromX(0);
        treeMove.setToX(-88);
        treeMove.setInterpolator(Interpolator.LINEAR);
        treeMove.setCycleCount(Animation.INDEFINITE);
        anims.add(treeMove);
        for (Group w : wheels) {
            RotateTransition spin = new RotateTransition(Duration.millis(520), w);
            spin.setAxis(Rotate.Z_AXIS);
            spin.setByAngle(360);
            spin.setInterpolator(Interpolator.LINEAR);
            spin.setCycleCount(Animation.INDEFINITE);
            anims.add(spin);
        }
        TranslateTransition bob = new TranslateTransition(Duration.millis(340), van);
        bob.setFromY(-2.6);
        bob.setToY(-1.2);
        bob.setAutoReverse(true);
        bob.setInterpolator(Interpolator.EASE_BOTH);
        bob.setCycleCount(Animation.INDEFINITE);
        anims.add(bob);
    }

    private static Sphere sphereAt(double r, Color c, double x, double y, double z) {
        Sphere s = Shapes3D.sphere(r, c);
        s.setTranslateX(x);
        s.setTranslateY(y);
        s.setTranslateZ(z);
        return s;
    }

    /** Stage 4: parcel lands on a glowing pad and confetti bursts out. */
    private void delivered3d() {
        Cylinder pad = Shapes3D.cylinder(38, 3, Color.web("#10B981"));
        pad.setTranslateY(22);
        PhongMaterial glowMat = new PhongMaterial(Color.rgb(52, 211, 153, 0.5));
        Cylinder glowRing = new Cylinder(44, 0.6, 40);
        glowRing.setMaterial(glowMat);
        glowRing.setTranslateY(20.5);
        PointLight glowLight = new PointLight(Color.rgb(52, 211, 153));
        glowLight.setTranslateY(-30);
        glowLight.setTranslateZ(-80);

        Group pkg = Shapes3D.parcel(40, Shapes3D.CARDBOARD, Shapes3D.GREEN);
        pkg.setTranslateY(-130);
        Group badge = new Group(
                sphereAt(9, Shapes3D.GREEN, 0, -40, 0),
                rotated(Shapes3D.box(6, 2.4, 2.4, Color.WHITE), -2.5, -38.5, 45),
                rotated(Shapes3D.box(12, 2.4, 2.4, Color.WHITE), 1.5, -40.5, -45));
        badge.setTranslateZ(-8);
        badge.setScaleX(0.01);
        badge.setScaleY(0.01);
        badge.setScaleZ(0.01);

        Color[] palette = {Color.web("#F472B6"), Color.web("#FACC15"), Color.web("#38BDF8"),
                Color.web("#34D399"), Color.web("#A78BFA"), Color.web("#FB923C")};
        int n = 36;
        Group confetti = new Group();
        Timeline burst = new Timeline();
        double t0 = 900; // ms: moment of impact
        for (int i = 0; i < n; i++) {
            Box piece = Shapes3D.box(4.5, 0.8, 2.6, palette[i % palette.length]);
            piece.setOpacity(0);
            confetti.getChildren().add(piece);
            double ang = random.nextDouble() * Math.PI * 2;
            double speed = 34 + random.nextDouble() * 56;
            double dx = Math.cos(ang) * speed;
            double dz = Math.sin(ang) * speed * 0.8;
            double apex = -(46 + random.nextDouble() * 40);
            double spinEnd = 360 + random.nextDouble() * 540;
            piece.setRotationAxis(new Point3D(random.nextDouble(), random.nextDouble(), random.nextDouble() + 0.1));
            burst.getKeyFrames().addAll(
                    new KeyFrame(Duration.ZERO, new KeyValue(piece.opacityProperty(), 0),
                            new KeyValue(piece.translateXProperty(), 0), new KeyValue(piece.translateYProperty(), 12),
                            new KeyValue(piece.translateZProperty(), 0), new KeyValue(piece.rotateProperty(), 0)),
                    new KeyFrame(Duration.millis(t0), new KeyValue(piece.opacityProperty(), 0)),
                    new KeyFrame(Duration.millis(t0 + 1), new KeyValue(piece.opacityProperty(), 1),
                            new KeyValue(piece.translateXProperty(), 0), new KeyValue(piece.translateYProperty(), 12),
                            new KeyValue(piece.translateZProperty(), 0)),
                    new KeyFrame(Duration.millis(t0 + 700),
                            new KeyValue(piece.translateYProperty(), apex, Interpolator.EASE_OUT)),
                    new KeyFrame(Duration.millis(t0 + 2400),
                            new KeyValue(piece.translateXProperty(), dx, Interpolator.LINEAR),
                            new KeyValue(piece.translateZProperty(), dz, Interpolator.LINEAR),
                            new KeyValue(piece.translateYProperty(), 26, Interpolator.EASE_IN),
                            new KeyValue(piece.rotateProperty(), spinEnd, Interpolator.LINEAR),
                            new KeyValue(piece.opacityProperty(), 1)),
                    new KeyFrame(Duration.millis(t0 + 2900), new KeyValue(piece.opacityProperty(), 0)));
        }
        stageRoot.getChildren().addAll(pad, glowRing, pkg, badge, confetti, glowLight);

        burst.getKeyFrames().addAll(
                new KeyFrame(Duration.ZERO, new KeyValue(pkg.translateYProperty(), -130),
                        new KeyValue(badge.scaleXProperty(), 0.01), new KeyValue(badge.scaleYProperty(), 0.01),
                        new KeyValue(badge.scaleZProperty(), 0.01)),
                new KeyFrame(Duration.millis(t0), new KeyValue(pkg.translateYProperty(), 4, Interpolator.EASE_IN)),
                new KeyFrame(Duration.millis(t0 + 150), new KeyValue(pkg.translateYProperty(), -10, Interpolator.EASE_OUT)),
                new KeyFrame(Duration.millis(t0 + 300), new KeyValue(pkg.translateYProperty(), 4, Interpolator.EASE_IN)),
                new KeyFrame(Duration.millis(t0 + 450), new KeyValue(badge.scaleXProperty(), 0.01),
                        new KeyValue(badge.scaleYProperty(), 0.01), new KeyValue(badge.scaleZProperty(), 0.01)),
                new KeyFrame(Duration.millis(t0 + 800), new KeyValue(badge.scaleXProperty(), 1.0, Interpolator.EASE_OUT),
                        new KeyValue(badge.scaleYProperty(), 1.0, Interpolator.EASE_OUT),
                        new KeyValue(badge.scaleZProperty(), 1.0, Interpolator.EASE_OUT)),
                new KeyFrame(Duration.millis(6500), new KeyValue(pkg.translateYProperty(), 4),
                        new KeyValue(badge.scaleXProperty(), 1.0), new KeyValue(badge.scaleYProperty(), 1.0),
                        new KeyValue(badge.scaleZProperty(), 1.0)));
        burst.setCycleCount(Animation.INDEFINITE);
        anims.add(burst);

        Timeline glow = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(glowRing.scaleXProperty(), 1.0),
                        new KeyValue(glowRing.scaleZProperty(), 1.0), new KeyValue(glowRing.opacityProperty(), 0.9)),
                new KeyFrame(Duration.millis(1300), new KeyValue(glowRing.scaleXProperty(), 1.3, Interpolator.EASE_BOTH),
                        new KeyValue(glowRing.scaleZProperty(), 1.3, Interpolator.EASE_BOTH),
                        new KeyValue(glowRing.opacityProperty(), 0.25, Interpolator.EASE_BOTH)));
        glow.setAutoReverse(true);
        glow.setCycleCount(Animation.INDEFINITE);
        anims.add(glow);

        RotateTransition spin = new RotateTransition(Duration.seconds(18), stageRoot);
        spin.setAxis(Rotate.Y_AXIS);
        spin.setFromAngle(-18);
        spin.setToAngle(18);
        spin.setInterpolator(Interpolator.EASE_BOTH);
        spin.setAutoReverse(true);
        spin.setCycleCount(Animation.INDEFINITE);
        anims.add(spin);
    }

    // =================================================================== 2D fallback

    private Node create2d() {
        flatRoot = new Pane();
        flatRoot.setPrefSize(width, height);
        flatRoot.setMinSize(width, height);
        flatRoot.setMaxSize(width, height);
        flatRoot.setMouseTransparent(true);
        Rectangle clip = new Rectangle(width, height);
        flatRoot.setClip(clip);
        return flatRoot;
    }

    private Text emoji(String s, double size, double x, double y) {
        Text t = new Text(s);
        t.setFont(Font.font("Segoe UI Emoji", size));
        t.setX(x);
        t.setY(y);
        return t;
    }

    private void buildStage2d(int s) {
        double cx = width / 2;
        double cy = height / 2;
        switch (s) {
            case 0 -> {
                Text cart = emoji("🛒", 54, cx - 40, cy + 26);
                Text pkg = emoji("📦", 30, cx - 4, cy - 30);
                flatRoot.getChildren().addAll(cart, pkg);
                Timeline drop = new Timeline(
                        new KeyFrame(Duration.ZERO, new KeyValue(pkg.translateYProperty(), -50)),
                        new KeyFrame(Duration.millis(600), new KeyValue(pkg.translateYProperty(), 14, Interpolator.EASE_IN)),
                        new KeyFrame(Duration.millis(780), new KeyValue(pkg.translateYProperty(), 2, Interpolator.EASE_OUT)),
                        new KeyFrame(Duration.millis(950), new KeyValue(pkg.translateYProperty(), 14, Interpolator.EASE_IN)),
                        new KeyFrame(Duration.millis(3200), new KeyValue(pkg.translateYProperty(), 14)),
                        new KeyFrame(Duration.millis(3201), new KeyValue(pkg.translateYProperty(), -50)));
                drop.setCycleCount(Animation.INDEFINITE);
                anims.add(drop);
                TranslateTransition roll = new TranslateTransition(Duration.seconds(1.8), cart);
                roll.setFromX(-8);
                roll.setToX(8);
                roll.setAutoReverse(true);
                roll.setInterpolator(Interpolator.EASE_BOTH);
                roll.setCycleCount(Animation.INDEFINITE);
                anims.add(roll);
            }
            case 1 -> {
                Circle ring = new Circle(cx, cy + 4, 30, Color.TRANSPARENT);
                ring.setStroke(Color.web("#10B981"));
                ring.setStrokeWidth(3);
                Text pkg = emoji("📦", 60, cx - 32, cy + 22);
                Text ok = emoji("✅", 28, cx + 12, cy - 22);
                flatRoot.getChildren().addAll(ring, pkg, ok);
                Timeline pulse = new Timeline(
                        new KeyFrame(Duration.ZERO, new KeyValue(ring.scaleXProperty(), 0.7),
                                new KeyValue(ring.scaleYProperty(), 0.7), new KeyValue(ring.opacityProperty(), 0.9)),
                        new KeyFrame(Duration.millis(1700), new KeyValue(ring.scaleXProperty(), 2.2, Interpolator.EASE_OUT),
                                new KeyValue(ring.scaleYProperty(), 2.2, Interpolator.EASE_OUT),
                                new KeyValue(ring.opacityProperty(), 0, Interpolator.EASE_OUT)));
                pulse.setCycleCount(Animation.INDEFINITE);
                anims.add(pulse);
                ScaleTransition pop = new ScaleTransition(Duration.millis(900), ok);
                pop.setFromX(0.7);
                pop.setFromY(0.7);
                pop.setToX(1.15);
                pop.setToY(1.15);
                pop.setAutoReverse(true);
                pop.setCycleCount(Animation.INDEFINITE);
                anims.add(pop);
            }
            case 2 -> {
                Text pkg = emoji("📦", 62, cx - 34, cy + 24);
                Rectangle tape = new Rectangle(cx - 40, cy - 6, 80, 7);
                tape.setFill(Color.web("#F3E3C3"));
                tape.setStroke(Color.web("#C8935A"));
                tape.setScaleX(0.01);
                flatRoot.getChildren().addAll(pkg, tape);
                Timeline seal = new Timeline(
                        new KeyFrame(Duration.ZERO, new KeyValue(tape.scaleXProperty(), 0.01)),
                        new KeyFrame(Duration.millis(1300), new KeyValue(tape.scaleXProperty(), 1.0, Interpolator.EASE_OUT)),
                        new KeyFrame(Duration.millis(2800), new KeyValue(tape.scaleXProperty(), 1.0)),
                        new KeyFrame(Duration.millis(3000), new KeyValue(tape.scaleXProperty(), 0.01)));
                seal.setCycleCount(Animation.INDEFINITE);
                anims.add(seal);
                ScaleTransition squash = new ScaleTransition(Duration.millis(700), pkg);
                squash.setFromY(1.0);
                squash.setToY(0.94);
                squash.setAutoReverse(true);
                squash.setCycleCount(Animation.INDEFINITE);
                anims.add(squash);
            }
            case 3 -> {
                Rectangle road = new Rectangle(0, cy + 22, width, 26);
                road.setFill(Color.web("#334155"));
                Pane dashes = new Pane();
                for (int i = 0; i < 14; i++) {
                    Rectangle d = new Rectangle(i * 44, cy + 34, 22, 3);
                    d.setFill(Color.web("#F8FAFC"));
                    dashes.getChildren().add(d);
                }
                Text van = emoji("🚚", 54, cx - 30, cy + 26);
                flatRoot.getChildren().addAll(road, dashes, van);
                TranslateTransition dm = new TranslateTransition(Duration.millis(900), dashes);
                dm.setFromX(0);
                dm.setToX(-44);
                dm.setInterpolator(Interpolator.LINEAR);
                dm.setCycleCount(Animation.INDEFINITE);
                anims.add(dm);
                TranslateTransition bob = new TranslateTransition(Duration.millis(340), van);
                bob.setFromY(-2);
                bob.setToY(1);
                bob.setAutoReverse(true);
                bob.setCycleCount(Animation.INDEFINITE);
                anims.add(bob);
            }
            case 4 -> {
                Circle glow = new Circle(cx, cy + 30, 40, Color.web("#34D399", 0.35));
                Text pkg = emoji("📦", 58, cx - 32, cy + 30);
                Text party = emoji("🎉", 30, cx + 22, cy - 18);
                Pane confetti = new Pane();
                Color[] palette = {Color.web("#F472B6"), Color.web("#FACC15"), Color.web("#38BDF8"),
                        Color.web("#34D399"), Color.web("#A78BFA"), Color.web("#FB923C")};
                Timeline fall = new Timeline();
                for (int i = 0; i < 26; i++) {
                    Rectangle r = new Rectangle(5, 9, palette[i % palette.length]);
                    r.setX(cx - 100 + random.nextDouble() * 200);
                    r.setY(-10);
                    confetti.getChildren().add(r);
                    double delay = random.nextDouble() * 1400;
                    fall.getKeyFrames().addAll(
                            new KeyFrame(Duration.ZERO, new KeyValue(r.translateYProperty(), -10),
                                    new KeyValue(r.rotateProperty(), 0)),
                            new KeyFrame(Duration.millis(delay), new KeyValue(r.translateYProperty(), -10)),
                            new KeyFrame(Duration.millis(delay + 1500),
                                    new KeyValue(r.translateYProperty(), height + 10, Interpolator.EASE_IN),
                                    new KeyValue(r.rotateProperty(), 360 + random.nextInt(400))),
                            new KeyFrame(Duration.millis(3200), new KeyValue(r.translateYProperty(), height + 10)));
                }
                fall.setCycleCount(Animation.INDEFINITE);
                anims.add(fall);
                flatRoot.getChildren().addAll(glow, pkg, party, confetti);
                Timeline pulse = new Timeline(
                        new KeyFrame(Duration.ZERO, new KeyValue(glow.scaleXProperty(), 1.0),
                                new KeyValue(glow.scaleYProperty(), 1.0)),
                        new KeyFrame(Duration.millis(1200), new KeyValue(glow.scaleXProperty(), 1.3, Interpolator.EASE_BOTH),
                                new KeyValue(glow.scaleYProperty(), 1.3, Interpolator.EASE_BOTH)));
                pulse.setAutoReverse(true);
                pulse.setCycleCount(Animation.INDEFINITE);
                anims.add(pulse);
            }
            default -> {
                Group cube = ParcelScene.isometricCube(34);
                cube.setTranslateX(cx);
                cube.setTranslateY(cy);
                flatRoot.getChildren().add(cube);
                TranslateTransition bob = new TranslateTransition(Duration.seconds(2), cube);
                bob.setFromY(cy - 5);
                bob.setToY(cy + 5);
                bob.setAutoReverse(true);
                bob.setInterpolator(Interpolator.EASE_BOTH);
                bob.setCycleCount(Animation.INDEFINITE);
                anims.add(bob);
            }
        }
    }
}

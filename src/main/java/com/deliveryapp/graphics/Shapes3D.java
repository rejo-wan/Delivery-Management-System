package com.deliveryapp.graphics;

import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.Cylinder;
import javafx.scene.shape.Sphere;
import javafx.scene.transform.Rotate;

/** Tiny geometry kit: every model in the app is built from a handful of Box/Cylinder/Sphere nodes. */
final class Shapes3D {
    static final Color CARDBOARD = Color.web("#C8935A");
    static final Color CARDBOARD_DARK = Color.web("#A9743F");
    static final Color TAPE = Color.web("#F3E3C3");
    static final Color BLUE = Color.web("#2563EB");
    static final Color GREEN = Color.web("#10B981");

    private Shapes3D() {
    }

    static PhongMaterial mat(Color c) {
        PhongMaterial m = new PhongMaterial(c);
        m.setSpecularColor(Color.color(1, 1, 1, 0.35));
        m.setSpecularPower(28);
        return m;
    }

    static Box box(double w, double h, double d, Color c) {
        Box b = new Box(w, h, d);
        b.setMaterial(mat(c));
        return b;
    }

    static Box boxAt(double w, double h, double d, Color c, double x, double y, double z) {
        Box b = box(w, h, d, c);
        b.setTranslateX(x);
        b.setTranslateY(y);
        b.setTranslateZ(z);
        return b;
    }

    static Cylinder cylinder(double r, double h, Color c) {
        Cylinder cyl = new Cylinder(r, h, 24);
        cyl.setMaterial(mat(c));
        return cyl;
    }

    static Sphere sphere(double r, Color c) {
        Sphere s = new Sphere(r, 16);
        s.setMaterial(mat(c));
        return s;
    }

    /** A wheel whose axle runs along Z. The returned group can be spun around Z. */
    static Group wheel(double r, double width, Color tire) {
        Cylinder c = cylinder(r, width, tire);
        c.setRotationAxis(Rotate.X_AXIS);
        c.setRotate(90);
        Box spoke = box(r * 1.5, r * 0.35, width + 0.6, Color.web("#CBD5E1"));
        return new Group(c, spoke);
    }

    /**
     * A cardboard parcel: body, a tape strip wrapped over the top and sides, and a front label.
     * Front is the -Z side (towards the default camera). Height is 0.7 of the edge length.
     */
    static Group parcel(double s, Color card, Color accent) {
        double h = s * 0.7;
        Box body = box(s, h, s, card);
        Box tape = box(s * 0.2, h + 0.8, s + 0.8, TAPE);
        Box label = boxAt(s * 0.4, s * 0.26, 0.6, Color.web("#F8FAFC"), s * 0.18, h * 0.05, -(s / 2 + 0.35));
        Box labelBar = boxAt(s * 0.3, s * 0.05, 0.7, accent, s * 0.18, h * 0.05 + s * 0.05, -(s / 2 + 0.4));
        return new Group(body, tape, label, labelBar);
    }
}

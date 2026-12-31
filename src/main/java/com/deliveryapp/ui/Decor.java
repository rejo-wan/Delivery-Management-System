package com.deliveryapp.ui;

import javafx.scene.layout.Pane;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.Rectangle;

/** Decorative vector shapes (header ribbons, footer waves). They never take mouse input. */
final class Decor {
    private Decor() {
    }

    /** Two soft translucent ribbons sweeping across a header; colour comes from the CSS class "ribbon". */
    static Pane ribbons() {
        Path a = new Path();
        Path b = new Path();
        a.getStyleClass().add("ribbon");
        b.getStyleClass().addAll("ribbon", "ribbon-soft");
        Pane p = new Pane(a, b) {
            @Override
            protected void layoutChildren() {
                double w = getWidth();
                double h = getHeight();
                a.getElements().setAll(new MoveTo(w * 0.58, 0),
                        new CubicCurveTo(w * 0.70, h * 0.10, w * 0.64, h * 0.80, w * 0.88, h),
                        new LineTo(w, h), new LineTo(w, 0), new ClosePath());
                b.getElements().setAll(new MoveTo(w * 0.30, h),
                        new CubicCurveTo(w * 0.45, h * 0.40, w * 0.60, h * 1.10, w * 0.80, h * 0.30),
                        new LineTo(w * 0.84, h * 0.10), new CubicCurveTo(w * 0.62, h * 0.9, w * 0.50, h * 0.2, w * 0.36, h),
                        new ClosePath());
            }
        };
        p.setMouseTransparent(true);
        clipToBounds(p);
        return p;
    }

    /** Wavy top edge for page footers; fill comes from the CSS class "wave". */
    static Pane wave() {
        Path w = new Path();
        w.getStyleClass().add("wave");
        Pane p = new Pane(w) {
            @Override
            protected void layoutChildren() {
                double width = getWidth();
                double h = getHeight();
                w.getElements().setAll(new MoveTo(0, h * 0.42),
                        new CubicCurveTo(width * 0.18, h * 0.02, width * 0.38, h * 0.95, width * 0.58, h * 0.40),
                        new CubicCurveTo(width * 0.75, h * 0.0, width * 0.90, h * 0.55, width, h * 0.22),
                        new LineTo(width, h), new LineTo(0, h), new ClosePath());
            }
        };
        p.setMouseTransparent(true);
        return p;
    }

    private static void clipToBounds(Pane p) {
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(p.widthProperty());
        clip.heightProperty().bind(p.heightProperty());
        p.setClip(clip);
    }
}

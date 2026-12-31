package com.deliveryapp.ui;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.PauseTransition;
import javafx.animation.TranslateTransition;
import javafx.scene.Node;
import javafx.scene.input.MouseEvent;
import javafx.util.Duration;

import java.util.List;

/**
 * Short presentation-only transitions (hover, press, reveal). They never call business code and are
 * never awaited, so they cannot delay or duplicate an action.
 */
public final class Motion {
    private Motion() {
    }

    /** Hover grow / press shrink feedback for buttons. Does not touch the node's action handler. */
    public static void feedback(Node node) {
        ScaleTransition st = new ScaleTransition(Duration.millis(110), node);
        st.setInterpolator(Interpolator.EASE_BOTH);
        node.addEventHandler(MouseEvent.MOUSE_ENTERED, e -> scaleTo(st, 1.03));
        node.addEventHandler(MouseEvent.MOUSE_EXITED, e -> scaleTo(st, 1.0));
        node.addEventHandler(MouseEvent.MOUSE_PRESSED, e -> scaleTo(st, 0.97));
        node.addEventHandler(MouseEvent.MOUSE_RELEASED,
                e -> scaleTo(st, node.isHover() ? 1.03 : 1.0));
    }

    private static void scaleTo(ScaleTransition st, double target) {
        st.stop();
        st.setToX(target);
        st.setToY(target);
        st.playFromStart();
    }

    /** Fade-in used when a hidden panel (table, journey card) is revealed by a button click. */
    public static void reveal(Node node) {
        node.setOpacity(0);
        FadeTransition ft = new FadeTransition(Duration.millis(220), node);
        ft.setToValue(1);
        ft.setInterpolator(Interpolator.EASE_OUT);
        ft.setOnFinished(e -> node.setOpacity(1));
        ft.play();
    }

    /** Fade plus small upward slide for first display of a view. */
    public static void enter(Node node) {
        node.setOpacity(0);
        node.setTranslateY(14);
        FadeTransition ft = new FadeTransition(Duration.millis(320), node);
        ft.setToValue(1);
        TranslateTransition tt = new TranslateTransition(Duration.millis(320), node);
        tt.setToY(0);
        tt.setInterpolator(Interpolator.EASE_OUT);
        ft.setOnFinished(e -> {
            node.setOpacity(1);
            node.setTranslateY(0);
        });
        ft.play();
        tt.play();
    }

    /** Card hover: rises a few pixels while the pointer is over it. Never touches the node's handlers. */
    public static void lift(Node node) {
        TranslateTransition up = new TranslateTransition(Duration.millis(150), node);
        up.setInterpolator(Interpolator.EASE_OUT);
        node.addEventHandler(MouseEvent.MOUSE_ENTERED, e -> {
            up.stop();
            up.setToY(-5);
            up.playFromStart();
        });
        node.addEventHandler(MouseEvent.MOUSE_EXITED, e -> {
            up.stop();
            up.setToY(0);
            up.playFromStart();
        });
        node.addEventHandler(MouseEvent.MOUSE_PRESSED, e -> {
            up.stop();
            node.setTranslateY(-2);
        });
    }

    /** Staggered fade/slide-in of the given nodes (first display of a dashboard). Purely visual. */
    public static Animation cascade(List<? extends Node> nodes) {
        ParallelTransition all = new ParallelTransition();
        int i = 0;
        for (Node n : nodes) {
            n.setOpacity(0);
            n.setTranslateY(18);
            FadeTransition ft = new FadeTransition(Duration.millis(380), n);
            ft.setToValue(1);
            TranslateTransition tt = new TranslateTransition(Duration.millis(380), n);
            tt.setToY(0);
            tt.setInterpolator(Interpolator.EASE_OUT);
            ParallelTransition one = new ParallelTransition(ft, tt);
            SequentialTransition seq = new SequentialTransition(new PauseTransition(Duration.millis(70.0 * i)), one);
            all.getChildren().add(seq);
            i++;
        }
        all.setOnFinished(e -> {
            for (Node n : nodes) {
                n.setOpacity(1);
                n.setTranslateY(0);
            }
        });
        all.play();
        return all;
    }

    /** Show or hide a node so that it neither paints nor takes layout space (QWidget::show/hide). */
    public static void setShown(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }
}

package com.deliveryapp.graphics;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

import java.util.Random;

/** A small number of softly floating dots behind the landing page content (purely decorative). */
public final class ParticleField extends Pane {
    private final AnimGroup anims = new AnimGroup();

    public ParticleField(int count) {
        setMouseTransparent(true);
        Random rnd = new Random(11);
        for (int i = 0; i < count; i++) {
            double r = 1.5 + rnd.nextDouble() * 3.0;
            Circle c = new Circle(r, rnd.nextBoolean() ? Color.web("#60A5FA") : Color.web("#A78BFA"));
            c.setOpacity(0.15);
            final double fx = rnd.nextDouble();
            final double fy = 0.15 + rnd.nextDouble() * 0.85;
            c.centerXProperty().bind(widthProperty().multiply(fx));
            c.centerYProperty().bind(heightProperty().multiply(fy));
            getChildren().add(c);

            TranslateTransition drift = new TranslateTransition(Duration.seconds(7 + rnd.nextDouble() * 7), c);
            drift.setByY(-(40 + rnd.nextDouble() * 60));
            drift.setByX(-12 + rnd.nextDouble() * 24);
            drift.setInterpolator(Interpolator.EASE_BOTH);
            FadeTransition fade = new FadeTransition(drift.getDuration(), c);
            fade.setFromValue(0.08);
            fade.setToValue(0.55);
            ParallelTransition both = new ParallelTransition(drift, fade);
            both.setAutoReverse(true);
            both.setCycleCount(Animation.INDEFINITE);
            anims.add(both);
        }
    }

    public void play() {
        anims.play();
    }

    public void pause() {
        anims.pause();
    }
}

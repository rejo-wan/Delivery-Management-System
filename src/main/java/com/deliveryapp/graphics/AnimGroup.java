package com.deliveryapp.graphics;

import javafx.animation.Animation;

import java.util.ArrayList;
import java.util.List;

/**
 * Collects the decorative animations of one view so they can be paused while the view is hidden
 * and resumed when it is shown again. Nothing here starts a business operation.
 */
public final class AnimGroup {
    private final List<Animation> animations = new ArrayList<>();
    private boolean running;

    public <T extends Animation> T add(T animation) {
        if (!animations.contains(animation)) {
            animations.add(animation);
        }
        if (running) {
            animation.play();
        }
        return animation;
    }

    public void remove(Animation animation) {
        animation.stop();
        animations.remove(animation);
    }

    public void play() {
        running = true;
        for (Animation a : animations) {
            if (a.getStatus() != Animation.Status.RUNNING) {
                a.play();
            }
        }
    }

    public void pause() {
        running = false;
        for (Animation a : animations) {
            if (a.getStatus() == Animation.Status.RUNNING) {
                a.pause();
            }
        }
    }

    public void clear() {
        for (Animation a : animations) {
            a.stop();
        }
        animations.clear();
    }

    public boolean isRunning() {
        return running;
    }
}

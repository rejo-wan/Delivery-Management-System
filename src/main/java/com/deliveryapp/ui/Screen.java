package com.deliveryapp.ui;

import javafx.scene.Node;

/** A full-window view hosted by {@link MainWindow}. Animations run only between show and hide. */
public interface Screen {
    Node node();

    /** Called when the view becomes the visible one: start/resume its animations. */
    default void onShown() {
    }

    /** Called when the view is hidden or the window closes: pause its animations. */
    default void onHidden() {
    }
}

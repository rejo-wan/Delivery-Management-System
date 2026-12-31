package com.deliveryapp.ui;

import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.net.URL;
import java.util.HashMap;
import java.util.Map;

/** Bundled illustration loader (images live in {@code /images}); purely decorative, never touches data. */
public final class Art {
    private static final Map<String, Image> CACHE = new HashMap<>();

    private Art() {
    }

    public static Image image(String name) {
        return CACHE.computeIfAbsent(name, n -> {
            URL url = Art.class.getResource("/images/" + n);
            if (url == null) {
                throw new IllegalStateException("Missing resource /images/" + n);
            }
            return new Image(url.toExternalForm(), false);
        });
    }

    /** An ImageView scaled to the given height (aspect ratio kept, smooth filtering), ignoring mouse input. */
    public static ImageView viewH(String name, double height) {
        ImageView v = new ImageView(image(name));
        v.setPreserveRatio(true);
        v.setSmooth(true);
        v.setFitHeight(height);
        v.setMouseTransparent(true);
        return v;
    }

    public static ImageView viewW(String name, double width) {
        ImageView v = new ImageView(image(name));
        v.setPreserveRatio(true);
        v.setSmooth(true);
        v.setFitWidth(width);
        v.setMouseTransparent(true);
        return v;
    }
}

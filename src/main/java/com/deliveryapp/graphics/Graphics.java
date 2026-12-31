package com.deliveryapp.graphics;

import javafx.application.ConditionalFeature;
import javafx.application.Platform;

/** Capability check for real JavaFX 3D with an override for troubleshooting. */
public final class Graphics {
    /** Run with {@code -Ddelivery.graphics=2d} to force the 2D fallback. */
    public static final String MODE_PROPERTY = "delivery.graphics";

    private static Boolean cached;

    private Graphics() {
    }

    public static boolean is3dAvailable() {
        if (cached == null) {
            boolean forced2d = "2d".equalsIgnoreCase(System.getProperty(MODE_PROPERTY, ""));
            cached = !forced2d && Platform.isSupported(ConditionalFeature.SCENE3D);
        }
        return cached;
    }

    /** For tests/diagnostics. */
    public static void resetForTests() {
        cached = null;
    }
}

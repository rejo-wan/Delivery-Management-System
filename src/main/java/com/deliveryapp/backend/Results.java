package com.deliveryapp.backend;

/** Result holders replacing the C++ out-parameters ({@code std::string& message}, etc.). */
public final class Results {
    private Results() {
    }

    /** bool return value plus the {@code message} out-parameter. */
    public record Op(boolean ok, String message) {
    }

    /** placeOrder: bool, {@code tracking_id} and {@code message}. */
    public record Placed(boolean ok, String trackingId, String message) {
    }
}

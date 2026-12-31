package com.deliveryapp.ui;

import java.net.URL;

/** Central place for the bundled stylesheet and the colour tables shared by the table views. */
public final class Theme {
    private Theme() {
    }

    private static String css;

    public static String stylesheet() {
        if (css == null) {
            URL url = Theme.class.getResource("/css/app.css");
            if (url == null) {
                throw new IllegalStateException("Missing resource /css/app.css");
            }
            css = url.toExternalForm();
        }
        return css;
    }

    /** Colour of the delivery-status text in admin/customer tables. */
    public static String statusColorFull(String status) {
        switch (status) {
            case "Placed":
                return "#D97706";
            case "Approved":
                return "#2563EB";
            case "Accepted":
                return "#0F766E";
            case "In Transit":
                return "#7C3AED";
            case "Delivered":
                return "#059669";
            default:
                return "#374151";
        }
    }

    /** Deliveryman tables only colour the last three statuses (Placed/Approved stay neutral). */
    public static String statusColorDeliveryman(String status) {
        switch (status) {
            case "Accepted":
                return "#0F766E";
            case "In Transit":
                return "#7C3AED";
            case "Delivered":
                return "#059669";
            default:
                return "#374151";
        }
    }

    public static String adminPayColor(String ps) {
        switch (ps) {
            case "Pending":
            case "Verification Pending":
                return "#D97706";
            case "Money Received":
                return "#7C3AED";
            case "Submitted":
                return "#DC2626";
            case "Payment Done":
                return "#059669";
            default:
                return "#64748B";
        }
    }

    public static String customerPayColor(String ps) {
        switch (ps) {
            case "Pending":
            case "Verification Pending":
                return "#D97706";
            case "Money Received":
                return "#7C3AED";
            case "Submitted":
                return "#2563EB";
            case "Payment Done":
                return "#059669";
            default:
                return "#64748B";
        }
    }

    /** The deliveryman helper uses the same palette as the customer helper. */
    public static String deliverymanPayColor(String ps) {
        return customerPayColor(ps);
    }

    public static String bold(String color) {
        return "-fx-text-fill: " + color + "; -fx-font-weight: bold;";
    }
}

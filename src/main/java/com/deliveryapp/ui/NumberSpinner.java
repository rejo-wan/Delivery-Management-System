package com.deliveryapp.ui;

import com.deliveryapp.util.Fmt;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.ReadOnlyDoubleWrapper;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.util.StringConverter;

/**
 * Stand-in for QDoubleSpinBox: fixed decimals, a suffix, a [min,max] range and a step. The value
 * is rounded to the configured decimals; text that is not a number inside the range is ignored
 * (the previous valid value is kept) and the text is restored when editing finishes.
 */
public final class NumberSpinner extends Spinner<Double> {
    private final double min;
    private final double max;
    private final int decimals;
    private final String suffix;
    private final ReadOnlyDoubleWrapper live = new ReadOnlyDoubleWrapper();

    public NumberSpinner(double min, double max, double initial, double step, int decimals, String suffix) {
        this.min = min;
        this.max = max;
        this.decimals = decimals;
        this.suffix = suffix;

        SpinnerValueFactory.DoubleSpinnerValueFactory factory =
                new SpinnerValueFactory.DoubleSpinnerValueFactory(min, max, clampRound(initial), step);
        factory.setConverter(new StringConverter<>() {
            @Override
            public String toString(Double v) {
                return format(v == null ? 0.0 : v);
            }

            @Override
            public Double fromString(String s) {
                Double parsed = parse(s);
                return parsed != null ? parsed : factory.getValue();
            }
        });
        setValueFactory(factory);
        setEditable(true);
        live.set(factory.getValue());
        getStyleClass().add("number-spinner");

        factory.valueProperty().addListener((o, a, b) -> {
            if (b != null) {
                live.set(b);
            }
        });
        // Live value follows every valid keystroke (QDoubleSpinBox keyboard tracking).
        getEditor().textProperty().addListener((o, a, b) -> {
            Double parsed = parse(b);
            if (parsed != null) {
                live.set(parsed);
            }
        });
        getEditor().focusedProperty().addListener((o, was, now) -> {
            if (!now) {
                commit();
            }
        });
        getEditor().setOnAction(e -> commit());
    }

    private String format(double v) {
        return Fmt.qtFixed(v, decimals) + suffix;
    }

    private double clampRound(double v) {
        return Double.parseDouble(Fmt.qtFixed(Math.max(min, Math.min(max, v)), decimals));
    }

    /** Returns the rounded value when the text is a number inside the range, otherwise null. */
    private Double parse(String text) {
        if (text == null) {
            return null;
        }
        String t = text.trim();
        if (!suffix.isEmpty() && t.endsWith(suffix.trim())) {
            t = t.substring(0, t.length() - suffix.trim().length()).trim();
        }
        try {
            double v = Double.parseDouble(t);
            if (Double.isNaN(v) || v < min || v > max) {
                return null;
            }
            return Double.parseDouble(Fmt.qtFixed(v, decimals));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Applies the text in the editor (or restores the last valid value) and normalises the text. */
    public void commit() {
        Double parsed = parse(getEditor().getText());
        double v = parsed != null ? parsed : live.get();
        getValueFactory().setValue(v);
        live.set(v);
        getEditor().setText(format(v));
    }

    /** QDoubleSpinBox::value(): last valid value, including text typed but not yet committed. */
    public double value() {
        return live.get();
    }

    public ReadOnlyDoubleProperty liveValueProperty() {
        return live.getReadOnlyProperty();
    }
}

package com.deliveryapp.ui;

import com.deliveryapp.model.CardDetails;
import com.deliveryapp.util.Cards;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;

import java.util.function.UnaryOperator;

/**
 * The four card fields (name, number, expiry, CVC) shared by the payment dialogs. The number is
 * grouped in fours and the brand shows as you type; pasting a card number works too. Card details
 * are only used for the payment itself.
 */
final class CardForm {
    final TextField name = new TextField();
    final TextField number = new TextField();
    final TextField expiry = new TextField();
    final PasswordField cvc = new PasswordField();
    final Label brand = new Label();

    CardForm() {
        name.setPromptText("Name as printed on the card");
        number.setPromptText("4242 4242 4242 4242");
        expiry.setPromptText("MM/YY");
        cvc.setPromptText("CVC");
        number.setTextFormatter(new TextFormatter<String>(c -> digitsField(c, 19, Cards::groupDigits)));
        expiry.setTextFormatter(new TextFormatter<String>(c -> digitsField(c, 4,
                d -> d.length() > 2 ? d.substring(0, 2) + "/" + d.substring(2) : d)));
        cvc.setTextFormatter(new TextFormatter<String>(c -> digitsField(c, 3, d -> d)));
        number.textProperty().addListener((obs, was, now) -> {
            Cards.Brand b = Cards.brandOf(now);
            brand.setText(b == null ? "" : b.label().toUpperCase());
        });
        brand.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        brand.setStyle("-fx-font-weight: bold; -fx-text-fill: #14195C;");
    }

    CardDetails details() {
        return new CardDetails(name.getText(), number.getText(), expiry.getText(), cvc.getText());
    }

    /** The problem with the typed card, or empty when every check passes. */
    java.util.Optional<String> problem() {
        try {
            Cards.check(details(), java.time.YearMonth.now());
            return java.util.Optional.empty();
        } catch (Cards.InvalidCardException e) {
            return java.util.Optional.of(e.getMessage());
        }
    }

    /**
     * Keeps only digits (at most {@code maxDigits}), shows them with {@code format} (e.g. spaces every
     * 4 digits) and keeps the cursor after the same digit, so typing and pasting both work.
     */
    private static TextFormatter.Change digitsField(TextFormatter.Change c, int maxDigits,
            UnaryOperator<String> format) {
        if (!c.isContentChange()) {
            return c;
        }
        String newText = c.getControlNewText();
        String digits = Cards.digits(newText);
        if (digits.length() > maxDigits) {
            digits = digits.substring(0, maxDigits);
        }
        int caret = Math.min(c.getCaretPosition(), newText.length());
        int digitsBeforeCaret = Math.min(Cards.digits(newText.substring(0, caret)).length(), digits.length());
        String formatted = format.apply(digits);
        int pos = 0;
        int seen = 0;
        while (pos < formatted.length() && seen < digitsBeforeCaret) {
            if (Character.isDigit(formatted.charAt(pos))) {
                seen++;
            }
            pos++;
        }
        c.setRange(0, c.getControlText().length());
        c.setText(formatted);
        c.selectRange(pos, pos);
        return c;
    }
}

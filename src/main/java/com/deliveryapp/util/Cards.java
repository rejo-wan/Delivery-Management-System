package com.deliveryapp.util;

import com.deliveryapp.model.CardDetails;

import java.time.YearMonth;

/**
 * Card checks done before any payment, the same ones real checkouts make: Visa or Mastercard,
 * a complete number that passes the Luhn checksum, an expiry date that has not passed, and a
 * 3-digit security code. Only the brand and the last 4 digits ever leave this class.
 */
public final class Cards {

    /** Card networks accepted. */
    public enum Brand {
        VISA("Visa"), MASTERCARD("Mastercard");

        private final String label;

        Brand(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** A card that passed every check. The full number stays in memory only for the payment. */
    public record CheckedCard(Brand brand, String number, String last4, int expMonth, int expYear) {

        /** "Visa ending in 4242". */
        public String label() {
            return brand.label() + " ending in " + last4;
        }

        @Override
        public String toString() {
            return label(); // never print the full number
        }
    }

    /** A card detail that is missing or wrong; the message is meant for the customer. */
    public static final class InvalidCardException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public InvalidCardException(String message) {
            super(message);
        }
    }

    private Cards() {
    }

    public static String digits(String text) {
        return text == null ? "" : text.replaceAll("\\D", "");
    }

    /** The card network from the first digits, or null if it is not Visa or Mastercard. */
    public static Brand brandOf(String number) {
        String d = digits(number);
        if (d.startsWith("4")) {
            return Brand.VISA;
        }
        if (d.length() >= 2) {
            int two = Integer.parseInt(d.substring(0, 2));
            if (two >= 51 && two <= 55) {
                return Brand.MASTERCARD;
            }
        }
        if (d.length() >= 4) {
            int four = Integer.parseInt(d.substring(0, 4));
            if (four >= 2221 && four <= 2720) {
                return Brand.MASTERCARD;
            }
        }
        return null;
    }

    /** The Luhn checksum every real card number passes; catches most typos. */
    public static boolean luhnValid(String number) {
        String d = digits(number);
        if (d.isEmpty()) {
            return false;
        }
        int sum = 0;
        boolean twice = false;
        for (int i = d.length() - 1; i >= 0; i--) {
            int n = d.charAt(i) - '0';
            if (twice) {
                n *= 2;
                if (n > 9) {
                    n -= 9;
                }
            }
            sum += n;
            twice = !twice;
        }
        return sum % 10 == 0;
    }

    /** "4242424242424242" -> "4242 4242 4242 4242". */
    public static String groupDigits(String number) {
        String d = digits(number);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < d.length(); i++) {
            if (i > 0 && i % 4 == 0) {
                b.append(' ');
            }
            b.append(d.charAt(i));
        }
        return b.toString();
    }

    /** Runs every check and throws a clear message for the first problem found. */
    public static CheckedCard check(CardDetails card, YearMonth today) {
        if (card == null) {
            throw new InvalidCardException("Enter your card details.");
        }
        String name = card.holderName() == null ? "" : card.holderName().strip();
        if (name.isEmpty()) {
            throw new InvalidCardException("Enter the name on the card.");
        }
        if (name.length() > 60 || !name.matches("[\\p{L} .'-]+")) {
            throw new InvalidCardException("Enter the name on the card as it is printed on it.");
        }

        String number = digits(card.number());
        if (number.isEmpty()) {
            throw new InvalidCardException("Enter the card number.");
        }
        Brand brand = brandOf(number);
        if (brand == null) {
            throw new InvalidCardException("We accept Visa and Mastercard only.");
        }
        boolean rightLength = brand == Brand.VISA
                ? number.length() == 13 || number.length() == 16 || number.length() == 19
                : number.length() == 16;
        if (!rightLength) {
            throw new InvalidCardException("The card number is incomplete.");
        }
        if (!luhnValid(number)) {
            throw new InvalidCardException("The card number is not valid. Check it and try again.");
        }

        String expiry = digits(card.expiry());
        if (expiry.length() != 4) {
            throw new InvalidCardException("Enter the expiry date as MM/YY.");
        }
        int month = Integer.parseInt(expiry.substring(0, 2));
        int year = 2000 + Integer.parseInt(expiry.substring(2));
        if (month < 1 || month > 12) {
            throw new InvalidCardException("The expiry month must be between 01 and 12.");
        }
        YearMonth expires = YearMonth.of(year, month);
        if (expires.isBefore(today)) {
            throw new InvalidCardException("This card has expired.");
        }
        if (expires.isAfter(today.plusYears(20))) {
            throw new InvalidCardException("Check the expiry date on the card.");
        }

        String cvc = card.cvc() == null ? "" : card.cvc().strip();
        if (!cvc.matches("\\d{3}")) {
            throw new InvalidCardException("Enter the 3-digit security code (CVC) from the back of the card.");
        }
        return new CheckedCard(brand, number, number.substring(number.length() - 4), month, year);
    }
}

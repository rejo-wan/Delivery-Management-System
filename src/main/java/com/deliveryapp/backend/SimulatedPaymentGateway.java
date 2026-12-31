package com.deliveryapp.backend;

import com.deliveryapp.util.Cards;

import java.security.SecureRandom;
import java.util.Map;

/**
 * A card payment gateway in test mode, like the sandbox every real card provider offers. No real
 * money moves. Payments are decided by the card number, using the standard test cards: the
 * approval cards go through, the decline cards fail with the matching reason, and any other
 * (real) card is declined so it is never "charged". Card numbers are never stored or logged.
 */
final class SimulatedPaymentGateway {

    /** The charge was declined; the message is meant for the customer. */
    static final class PaymentDeclinedException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        PaymentDeclinedException(String message) {
            super(message);
        }
    }

    /** Test cards that are approved. */
    static final Map<String, String> APPROVED_TEST_CARDS = Map.of(
            "4242424242424242", "Visa",
            "4111111111111111", "Visa (classic test card)",
            "4000056655665556", "Visa (debit)",
            "5555555555554444", "Mastercard",
            "2223003122003222", "Mastercard (2-series)",
            "5200828282828210", "Mastercard (debit)");

    /** Test cards that are declined, with the message the customer sees. */
    static final Map<String, String> DECLINED_TEST_CARDS = Map.of(
            "4000000000000002", "Your card was declined. Try another card.",
            "4000000000009995", "Your card has insufficient funds. Try another card.",
            "4000000000000069", "Your card has expired. Try another card.",
            "4000000000000127", "Your card's security code (CVC) is incorrect.",
            "4000000000000119", "An error occurred while processing your card. Try again in a moment.");

    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * Charges a card that already passed {@link Cards#check}. Returns the provider's transaction
     * reference.
     *
     * @throws PaymentDeclinedException if the card is declined
     */
    String chargeCard(Cards.CheckedCard card) {
        String declined = DECLINED_TEST_CARDS.get(card.number());
        if (declined != null) {
            throw new PaymentDeclinedException(declined);
        }
        if (!APPROVED_TEST_CARDS.containsKey(card.number())) {
            throw new PaymentDeclinedException("Your card was declined. This payment is in test mode, so real "
                    + "cards are never charged. Use a test card such as 4242 4242 4242 4242.");
        }
        return "SIM-" + Long.toString(Math.abs(RANDOM.nextLong()), 36).toUpperCase();
    }
}

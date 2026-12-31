package com.deliveryapp;

import static org.junit.jupiter.api.Assertions.*;

import com.deliveryapp.backend.DeliveryBackend;
import com.deliveryapp.backend.Results.Op;
import com.deliveryapp.model.CardDetails;
import com.deliveryapp.model.Order;
import com.deliveryapp.util.Cards;
import java.nio.file.Path;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CardPaymentTest {
    @TempDir
    Path dir;

    private static CardDetails card(String number) {
        String expiry = String.format("12/%02d", (YearMonth.now().getYear() + 3) % 100);
        return new CardDetails("Rajowan Biswas", number, expiry, "123");
    }

    private Order order(DeliveryBackend b, String id) {
        return b.searchAllOrders(id).orElseThrow().order();
    }

    @Test
    void cardChecksRunLikeKinema() {
        YearMonth now = YearMonth.of(2026, 12);
        Cards.CheckedCard ok = Cards.check(card("4242 4242 4242 4242"), now);
        assertEquals(Cards.Brand.VISA, ok.brand());
        assertEquals("Visa ending in 4242", ok.label());
        assertEquals(Cards.Brand.MASTERCARD, Cards.check(card("5555555555554444"), now).brand());
        assertEquals("The card number is not valid. Check it and try again.",
                assertThrows(Cards.InvalidCardException.class, () -> Cards.check(card("4242424242424241"), now))
                        .getMessage());
        assertEquals("We accept Visa and Mastercard only.",
                assertThrows(Cards.InvalidCardException.class, () -> Cards.check(card("378282246310005"), now))
                        .getMessage());
        assertEquals("This card has expired.", assertThrows(Cards.InvalidCardException.class,
                () -> Cards.check(new CardDetails("A B", "4242424242424242", "11/26", "123"), now)).getMessage());
        assertEquals("Enter the 3-digit security code (CVC) from the back of the card.",
                assertThrows(Cards.InvalidCardException.class,
                        () -> Cards.check(new CardDetails("A B", "4242424242424242", "12/30", "12"), now))
                        .getMessage());
    }

    @Test
    void approvedTestCardMarksPaymentDone() {
        DeliveryBackend b = TestSupport.backend(dir);
        String id = TestSupport.place(b, "c1", 1).trackingId();
        Op r = b.payByCard(id, "c1", card("4242 4242 4242 4242"));
        assertTrue(r.ok(), r.message());
        assertTrue(r.message().startsWith("Card payment approved (Visa ending in 4242)."));
        Order o = order(b, id);
        assertEquals("Card", o.paymentMethod);
        assertEquals("Payment Done", o.paymentStatus);
        assertTrue(o.transactionId.startsWith("SIM-"));
        assertFalse(o.transactionId.contains("4242"));
        assertEquals("Payment method has already been set for this order.",
                b.payByCard(id, "c1", card("4242424242424242")).message());
    }

    @Test
    void declinedAndInvalidCardsLeaveTheOrderUnpaid() {
        DeliveryBackend b = TestSupport.backend(dir);
        String id = TestSupport.place(b, "c1", 1).trackingId();
        assertEquals("Your card was declined. Try another card.",
                b.payByCard(id, "c1", card("4000000000000002")).message());
        assertEquals("Your card has insufficient funds. Try another card.",
                b.payByCard(id, "c1", card("4000000000009995")).message());
        assertTrue(b.payByCard(id, "c1", card("4012888888881881")).message().contains("test mode"),
                "a real card is never charged");
        assertEquals("The card number is not valid. Check it and try again.",
                b.payByCard(id, "c1", card("4242424242424241")).message());
        assertEquals("", order(b, id).paymentMethod, "failed attempts do not mutate");
        assertEquals("This order does not belong to you.", b.payByCard(id, "c2", card("4242424242424242")).message());
        assertEquals("Order not found.", b.payByCard("Z0001", "c1", card("4242424242424242")).message());
        assertTrue(b.payByCard(id, "c1", card("5555555555554444")).ok(), "a good card still works afterwards");
    }

    @Test
    void cardNumberIsNeverSaved() throws Exception {
        DeliveryBackend b = TestSupport.backend(dir);
        String id = TestSupport.place(b, "c1", 1).trackingId();
        assertTrue(b.payByCard(id, "c1", card("4242 4242 4242 4242")).ok());
        for (Path file : java.nio.file.Files.list(dir).toList()) {
            if (java.nio.file.Files.isRegularFile(file)) {
                String text = java.nio.file.Files.readString(file);
                assertFalse(text.contains("4242424242424242") || text.contains("4242 4242 4242 4242"), file.toString());
            }
        }
    }
}

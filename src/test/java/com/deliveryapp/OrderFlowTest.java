package com.deliveryapp;

import static org.junit.jupiter.api.Assertions.*;

import com.deliveryapp.backend.DeliveryBackend;
import com.deliveryapp.backend.Results.Op;
import com.deliveryapp.backend.Results.Placed;
import com.deliveryapp.model.OrderEntry;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OrderFlowTest {
    @TempDir
    Path dir;

    private Placed place(DeliveryBackend b, String customer, double kg) {
        Placed p = TestSupport.place(b, customer, kg);
        assertTrue(p.ok());
        return p;
    }

    @Test
    void placeOrderCalculatesAndFormatsCharge() {
        DeliveryBackend b = TestSupport.backend(dir);
        Placed p = place(b, "c1", 2.5);
        assertTrue(p.trackingId().matches("[A-Z][1-9][0-9]{3}"), p.trackingId());
        assertEquals("Order placed successfully. Total delivery charge: 125.000 TAKA\n"
                + "Please select a payment method from My Orders.", p.message());
        OrderEntry e = b.searchAllOrders(p.trackingId()).orElseThrow();
        assertEquals("Placed", e.order().status);
        assertEquals(125.0, e.order().deliveryCharge);
        assertEquals("", e.order().assignedDeliverymanId);
        assertEquals("", e.order().paymentMethod);
    }

    @Test
    void backendRejectsZeroAndNegativeWeight() {
        DeliveryBackend b = TestSupport.backend(dir);
        Placed zero = TestSupport.place(b, "c1", 0);
        assertFalse(zero.ok());
        assertEquals("Weight must be greater than 0 KG.", zero.message());
        assertFalse(TestSupport.place(b, "c1", -3).ok());
        assertTrue(b.getAllOrdersSortedByStatus().isEmpty());
    }

    @Test
    void trackingIdsAreUniqueEvenWhenTheGeneratorCollides() {
        DeliveryBackend b = TestSupport.backend(dir, 1);
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 400; i++) {
            assertTrue(ids.add(place(b, "c1", 1).trackingId()), "duplicate tracking id");
        }
        assertEquals(400, b.getAllOrdersSortedByStatus().size());
    }

    @Test
    void chargeSurvivesRateChange() {
        DeliveryBackend b = TestSupport.backend(dir);
        TestSupport.signInAdmin(b);
        assertEquals(50.0, b.getChargePerKg());
        Placed p = place(b, "c1", 2);
        assertTrue(b.updateDeliveryConfig("80", "30").ok());
        assertEquals(100.0, b.searchAllOrders(p.trackingId()).orElseThrow().order().deliveryCharge,
                "existing order keeps the charge it was placed with");
        Placed q = place(b, "c1", 2);
        assertEquals(160.0, b.searchAllOrders(q.trackingId()).orElseThrow().order().deliveryCharge);
        // survives a restart too
        DeliveryBackend again = TestSupport.backend(dir);
        assertEquals(80.0, again.getChargePerKg());
        assertEquals(100.0, again.searchAllOrders(p.trackingId()).orElseThrow().order().deliveryCharge);
    }

    @Test
    void nonPositiveRateIsIgnored() {
        DeliveryBackend b = TestSupport.backend(dir);
        TestSupport.signInAdmin(b);
        assertFalse(b.updateDeliveryConfig("0", "30").ok());
        assertFalse(b.updateDeliveryConfig("-5", "30").ok());
        assertEquals(50.0, b.getChargePerKg());
    }

    @Test
    void approvalOnlyFromPlaced() {
        DeliveryBackend b = TestSupport.backend(dir);
        String id = place(b, "c1", 1).trackingId();
        Op ok = b.approveOrder(id);
        assertTrue(ok.ok());
        assertEquals("Order approved. Deliverymen can now accept it.", ok.message());
        Op again = b.approveOrder(id);
        assertFalse(again.ok());
        assertEquals("Unable to approve the selected order.", again.message());
        assertFalse(b.approveOrder("Z0000").ok());
    }

    @Test
    void availabilityFilteringAndAssignmentIsolation() {
        DeliveryBackend b = TestSupport.backend(dir);
        String placed = place(b, "c1", 1).trackingId();
        String approved = place(b, "c1", 1).trackingId();
        b.approveOrder(approved);
        List<OrderEntry> avail = b.getAvailableOrdersForDeliveryman();
        assertEquals(1, avail.size());
        assertEquals(approved, avail.get(0).trackingId());

        assertEquals("Delivery accepted. This order is now visible only in your profile.",
                b.acceptDelivery(approved, "dmA").message());
        assertTrue(b.getAvailableOrdersForDeliveryman().isEmpty());
        assertEquals(1, b.getDeliverymanOrdersSortedByStatus("dmA").size());
        assertTrue(b.getDeliverymanOrdersSortedByStatus("dmB").isEmpty());
        assertEquals("Accepted", b.searchAllOrders(approved).orElseThrow().order().status);

        Op second = b.acceptDelivery(approved, "dmB");
        assertFalse(second.ok());
        assertEquals("This order has already been accepted or is not ready for delivery.", second.message());
        assertEquals("dmA", b.searchAllOrders(approved).orElseThrow().order().assignedDeliverymanId);
        assertFalse(b.acceptDelivery(placed, "dmB").ok(), "Placed (unapproved) cannot be accepted");
        assertEquals("Order not found.", b.acceptDelivery("Q9999", "dmB").message());
    }

    @Test
    void statusUpdatesAreNotAForwardOnlyStateMachine() {
        DeliveryBackend b = TestSupport.backend(dir);
        String id = place(b, "c1", 1).trackingId();
        b.approveOrder(id);
        b.acceptDelivery(id, "dmA");
        // direct jump to Delivered, then reverse back, both permitted by the source
        assertEquals("Order " + id + " marked as Delivered.", b.updateDeliveryStatus(id, "dmA", "Delivered").message());
        assertTrue(b.updateDeliveryStatus(id, "dmA", "Accepted").ok());
        assertTrue(b.updateDeliveryStatus(id, "dmA", "In Transit").ok());
        // any string is accepted by the backend (only the UI limits the choices)
        assertTrue(b.updateDeliveryStatus(id, "dmA", "Anything").ok());
        assertEquals("Anything", b.searchAllOrders(id).orElseThrow().order().status);
    }

    @Test
    void unauthorizedStatusUpdateIsRejected() {
        DeliveryBackend b = TestSupport.backend(dir);
        String id = place(b, "c1", 1).trackingId();
        b.approveOrder(id);
        b.acceptDelivery(id, "dmA");
        Op r = b.updateDeliveryStatus(id, "dmB", "Delivered");
        assertFalse(r.ok());
        assertEquals("Invalid tracking ID or this order is not assigned to you.", r.message());
        assertFalse(b.updateDeliveryStatus("A0000", "dmA", "Delivered").ok());
        assertEquals("Accepted", b.searchAllOrders(id).orElseThrow().order().status);
    }

    @Test
    void roleScopedSearch() {
        DeliveryBackend b = TestSupport.backend(dir);
        String mine = place(b, "c1", 1).trackingId();
        String other = place(b, "c2", 1).trackingId();
        b.approveOrder(mine);
        b.acceptDelivery(mine, "dmA");

        assertTrue(b.searchAllOrders(other).isPresent());
        assertTrue(b.searchCustomerOrders("c1", mine).isPresent());
        assertTrue(b.searchCustomerOrders("c1", other).isEmpty(), "customer cannot find another customer's order");
        assertTrue(b.searchDeliveryOrders("dmA", mine).isPresent());
        assertTrue(b.searchDeliveryOrders("dmB", mine).isEmpty());
        assertTrue(b.searchDeliveryOrders("dmA", other).isEmpty());
        assertTrue(b.searchAllOrders(mine.toLowerCase()).isEmpty(), "search is case-sensitive");
    }

    @Test
    void customerOrdersAreInTrackingIdMapOrder() {
        DeliveryBackend b = TestSupport.backend(dir, 5);
        for (int i = 0; i < 30; i++) {
            place(b, "c1", 1);
        }
        List<String> ids = b.getCustomerOrders("c1").stream().map(OrderEntry::trackingId).toList();
        List<String> sorted = ids.stream().sorted().toList();
        assertEquals(sorted, ids, "std::map key order");
    }

    @Test
    void sortingParityStableBubbleSortByStatusString() {
        DeliveryBackend b = TestSupport.backend(dir, 9);
        String[] statuses = {"Placed", "Delivered", "Approved", "Placed", "In Transit", "Accepted", "Approved", "delivered"};
        for (String s : statuses) {
            String id = place(b, "c1", 1).trackingId();
            b.approveOrder(id);
            b.acceptDelivery(id, "dmA");
            b.updateDeliveryStatus(id, "dmA", s);
        }
        List<OrderEntry> byKey = b.getCustomerOrders("c1");
        List<OrderEntry> sorted = b.getAllOrdersSortedByStatus();
        // byte-order of status strings: uppercase before lowercase
        for (int i = 1; i < sorted.size(); i++) {
            assertTrue(sorted.get(i - 1).order().status.compareTo(sorted.get(i).order().status) <= 0);
        }
        assertEquals("delivered", sorted.get(sorted.size() - 1).order().status);
        // stability: equal statuses keep their original (tracking-id) order
        for (String s : new String[] {"Placed", "Approved"}) {
            List<String> expected = byKey.stream().filter(e -> e.order().status.equals(s)).map(OrderEntry::trackingId).toList();
            List<String> actual = sorted.stream().filter(e -> e.order().status.equals(s)).map(OrderEntry::trackingId).toList();
            assertEquals(expected, actual);
        }
    }

    @Test
    void bubbleSortAndLinearSearchStaticHelpers() {
        DeliveryBackend b = TestSupport.backend(dir);
        List<OrderEntry> empty = DeliveryBackend.bubbleSortOrdersByStatus(List.of());
        assertTrue(empty.isEmpty());
        assertEquals(-1, DeliveryBackend.linearSearchOrderByTrackingId(empty, "A1000"));
        String id = place(b, "c1", 1).trackingId();
        List<OrderEntry> one = b.getAllOrdersSortedByStatus();
        assertEquals(0, DeliveryBackend.linearSearchOrderByTrackingId(one, id));
        assertEquals(-1, DeliveryBackend.linearSearchOrderByTrackingId(one, id + " "));
    }

    @Test
    void paymentWorkflowCod() {
        DeliveryBackend b = TestSupport.backend(dir);
        String id = place(b, "c1", 1).trackingId();
        b.approveOrder(id);
        b.acceptDelivery(id, "dmA");
        assertEquals("This order does not belong to you.", b.setPaymentMethod(id, "c2", "COD", "", "").message());
        assertEquals("Cash on Delivery selected. Payment is pending until delivery.",
                b.setPaymentMethod(id, "c1", "COD", "", "").message());
        assertEquals("Payment method has already been set for this order.",
                b.setPaymentMethod(id, "c1", "bKash", "T1", "01711196925").message());
        assertEquals("COD cash has not been submitted by the deliveryman yet. Current status: Pending",
                b.acceptPayment(id).message());
        assertEquals("Money must be marked as Received before submission. Current status: Pending",
                b.submitCashToAdmin(id, "dmA").message());
        assertEquals("This order is not assigned to you.", b.markMoneyReceived(id, "dmB").message());
        assertTrue(b.markMoneyReceived(id, "dmA").ok());
        assertEquals("Payment status is not 'Pending'. Current status: Money Received",
                b.markMoneyReceived(id, "dmA").message());
        assertTrue(b.submitCashToAdmin(id, "dmA").ok());
        assertEquals("Payment accepted and marked as 'Payment Done'.", b.acceptPayment(id).message());
        assertEquals("Payment Done", b.searchAllOrders(id).orElseThrow().order().paymentStatus);
    }

    @Test
    void paymentWorkflowOnline() {
        DeliveryBackend b = TestSupport.backend(dir);
        String id = place(b, "c1", 1).trackingId();
        assertEquals("Transaction ID is required for online payment.", b.setPaymentMethod(id, "c1", "bKash", "", "01711196925").message());
        assertEquals("Mobile number is required for online payment.", b.setPaymentMethod(id, "c1", "Nagad", "T1", "").message());
        assertEquals("", b.searchAllOrders(id).orElseThrow().order().paymentMethod, "failed attempts do not mutate");
        assertEquals("Online payment submitted. Awaiting admin verification.",
                b.setPaymentMethod(id, "c1", "Rocket", "T1", "01711196925").message());
        // quirk kept from the source: an unassigned order has assigned id "" so the assignment check passes
        assertEquals("Only COD orders can be marked as money received.", b.markMoneyReceived(id, "").message());
        assertTrue(b.acceptPayment(id).ok());
        assertEquals("Online payment is not in 'Verification Pending' state. Current status: Payment Done",
                b.acceptPayment(id).message());
        assertEquals("Order not found.", b.acceptPayment("Z0001").message());
    }

    @Test
    void ordersAndRateSurviveRestart() {
        DeliveryBackend b = TestSupport.backend(dir);
        String id = place(b, "c1", 3.25).trackingId();
        b.setPaymentMethod(id, "c1", "bKash", "TX9", "01711196925");
        DeliveryBackend again = TestSupport.backend(dir);
        Optional<OrderEntry> e = again.searchAllOrders(id);
        assertTrue(e.isPresent());
        assertEquals(3.25, e.get().order().weightKg);
        assertEquals(162.5, e.get().order().deliveryCharge);
        assertEquals("Verification Pending", e.get().order().paymentStatus);
        assertEquals("TX9", e.get().order().transactionId);
    }
}

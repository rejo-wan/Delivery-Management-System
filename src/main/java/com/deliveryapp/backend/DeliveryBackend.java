package com.deliveryapp.backend;

import com.deliveryapp.backend.Results.Op;
import com.deliveryapp.backend.Results.Placed;
import com.deliveryapp.model.CardDetails;
import com.deliveryapp.model.Contact;
import com.deliveryapp.model.Order;
import com.deliveryapp.model.OrderEntry;
import com.deliveryapp.model.User;
import com.deliveryapp.persistence.DataCodec;
import com.deliveryapp.persistence.DataStore;
import com.deliveryapp.persistence.DeliveryData;
import com.deliveryapp.persistence.UpgradeBackup;
import com.deliveryapp.security.PasswordHasher;
import com.deliveryapp.util.Cards;
import com.deliveryapp.util.Fmt;
import com.deliveryapp.util.Text;
import com.deliveryapp.validation.Validators;

import java.nio.file.Path;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * Faithful port of {@code DeliveryBackend} (backend.h / backend.cpp). Business rules, messages,
 * quirks and save triggers follow the C++ source line by line; see WORKFLOW_PARITY.md.
 */
public final class DeliveryBackend {
    private final DeliveryData data = new DeliveryData();
    private final DataStore store;
    private final Random random;
    private final SimulatedPaymentGateway gateway = new SimulatedPaymentGateway();
    /** The account that signed in through {@link #login}; null when nobody is signed in. */
    private String sessionUserId;

    /** Uses the standard data location (see {@link DataStore#defaultDir()}). */
    public DeliveryBackend() {
        this(new DataStore(DataStore.defaultDir()), new Random());
    }

    public DeliveryBackend(Path dataDir) {
        this(new DataStore(dataDir), new Random());
    }

    public DeliveryBackend(DataStore store, Random random) {
        this.store = store;
        this.random = random;
        store.ensureDirectory(); // QDir().mkpath(dataDir) in the C++ constructor
    }

    /** Folder that holds settings.csv, users.csv and orders.csv. */
    public Path dataDir() {
        return store.directory();
    }

    // ---------------------------------------------------------------- persistence

    DataStore store() {
        return store;
    }

    private static final String SAVE_FAILED = "Your change could not be saved. Check that the data folder is "
            + "available and that the CSV files are not open in another program (such as Excel), then try again.";

    /**
     * Loads the CSV data. Records written by an older version are upgraded once: passwords are hashed and
     * phone numbers repaired, after a backup copy of the files has been made.
     */
    public synchronized DataStore.LoadOutcome loadData() {
        DataStore.LoadOutcome outcome = store.load(data);
        if (outcome != DataStore.LoadOutcome.READ_FAILED) {
            upgradeStoredData();
        }
        return outcome;
    }

    public synchronized boolean saveData() {
        return store.save(data);
    }

    private void upgradeStoredData() {
        Map<User, String> hashes = new LinkedHashMap<>();
        for (User u : data.users.values()) {
            if (!u.password.isEmpty() && !PasswordHasher.isHashed(u.password)) {
                hashes.put(u, PasswordHasher.hash(u.password));
            }
        }
        if (hashes.isEmpty() && !data.upgradeNeeded) {
            return;
        }
        Map<String, String> byId = new LinkedHashMap<>();
        hashes.forEach((u, h) -> byId.put(u.userId, h));
        if (!UpgradeBackup.create(store, byId)) {
            return; // without a backup the files are left exactly as they were
        }
        hashes.forEach((u, h) -> u.password = h);
        if (saveData()) {
            data.upgradeNeeded = false;
        }
    }

    // ---------------------------------------------------------------- helpers

    /** std::rand() % n replacement. */
    private int rand(int bound) {
        return random.nextInt(bound);
    }

    private String generateTrackingId() {
        String id;
        do {
            id = "" + (char) ('A' + rand(26)) + (1000 + rand(9000));
        } while (data.orders.containsKey(id));
        return id;
    }

    // ---------------------------------------------------------------- sorting / searching

    /** Stable bubble sort by status string (std::string comparison, case-sensitive). */
    public static List<OrderEntry> bubbleSortOrdersByStatus(List<OrderEntry> input) {
        List<OrderEntry> list = new ArrayList<>(input);
        int n = list.size();
        for (int i = 0; i < n - 1; i++) {
            boolean swapped = false;
            for (int j = 0; j < n - i - 1; j++) {
                if (Text.compareStdString(list.get(j).order().status, list.get(j + 1).order().status) > 0) {
                    OrderEntry tmp = list.get(j);
                    list.set(j, list.get(j + 1));
                    list.set(j + 1, tmp);
                    swapped = true;
                }
            }
            if (!swapped) {
                break;
            }
        }
        return list;
    }

    /** Linear search by tracking ID (case-sensitive); returns -1 when absent. */
    public static int linearSearchOrderByTrackingId(List<OrderEntry> list, String trackingId) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).trackingId().equals(trackingId)) {
                return i;
            }
        }
        return -1;
    }

    // ---------------------------------------------------------------- user management

    public boolean hasAdmin() {
        for (User u : data.users.values()) {
            if (u.role.equals("admin")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Field-by-field problems of a signup form, keyed by "name", "userId", "password", "mobile", "email",
     * "address" and "nid". Empty when the account can be created.
     */
    public synchronized Map<String, String> validateSignup(User user) {
        Map<String, String> errors = new LinkedHashMap<>();
        Validators.name("Name", user.name).ifPresent(m -> errors.put("name", m));
        Validators.userId(user.userId).ifPresent(m -> errors.put("userId", m));
        if (user.password.isEmpty()) {
            errors.put("password", "Password is required.");
        }
        Validators.mobile("Mobile number", user.mobile).ifPresent(m -> errors.put("mobile", m));
        Validators.email(user.email).ifPresent(m -> errors.put("email", m));
        if (!user.role.equals("admin")) {
            Validators.address("Address", user.address).ifPresent(m -> errors.put("address", m));
        }
        if (user.role.equals("deliveryman")) {
            Validators.nid(user.nid).ifPresent(m -> errors.put("nid", m));
        }
        if (!errors.containsKey("userId") && userIdTaken(user.userId.strip())) {
            errors.put("userId", "User ID already exists.");
        }
        if (!errors.containsKey("email") && !findUserIdsByEmail(user.role, user.email).isEmpty()) {
            errors.put("email", "This email is already registered for this account type.");
        }
        if (user.role.equals("deliveryman") && !errors.containsKey("nid")) {
            for (User other : data.users.values()) {
                if (other.role.equals("deliveryman") && other.nid.equals(user.nid.strip())) {
                    errors.put("nid", "This NID number is already registered.");
                }
            }
        }
        return errors;
    }

    private boolean userIdTaken(String userId) {
        return data.users.containsKey(userId)
                || data.unreadUsers.stream().anyMatch(r -> !r.isEmpty() && r.get(0).equals(userId));
    }

    public synchronized Op createUser(User user) {
        if (!DataCodec.isValidRole(user.role)) {
            return new Op(false, "Unknown account type.");
        }
        if (user.role.equals("admin") && hasAdmin()) {
            return new Op(false, "Only one admin account is allowed.");
        }
        Map<String, String> errors = validateSignup(user);
        if (!errors.isEmpty()) {
            return new Op(false, String.join("\n", errors.values()));
        }
        User u = user.copy();
        u.name = u.name.strip();
        u.userId = u.userId.strip();
        u.mobile = Validators.normalizeMobile(u.mobile);
        u.email = u.email.strip();
        u.address = u.address.strip();
        u.nid = u.role.equals("deliveryman") ? u.nid.strip() : "";
        u.password = PasswordHasher.hash(user.password);
        data.users.put(u.userId, u);
        if (!saveData()) {
            data.users.remove(u.userId);
            return new Op(false, SAVE_FAILED);
        }
        return new Op(true, u.role + " account created successfully. Please login now.");
    }

    /** True when ID, password and role match; that account then counts as signed in. */
    public synchronized boolean login(String userId, String password, String role) {
        User u = data.users.get(userId);
        boolean ok = u != null && u.role.equals(role) && PasswordHasher.verify(password, u.password);
        if (ok) {
            sessionUserId = userId;
        }
        return ok;
    }

    public synchronized void logout() {
        sessionUserId = null;
    }

    private boolean adminSignedIn() {
        User u = sessionUserId == null ? null : data.users.get(sessionUserId);
        return u != null && u.role.equals("admin");
    }

    /** A copy of the account without its password hash. */
    public synchronized Optional<User> getUser(String userId) {
        User u = data.users.get(userId);
        if (u == null) {
            return Optional.empty();
        }
        User copy = u.copy();
        copy.password = "";
        return Optional.of(copy);
    }

    public synchronized Op changePassword(String userId, String oldPassword, String newPassword) {
        User u = data.users.get(userId);
        if (u == null) {
            return new Op(false, "User not found.");
        }
        if (!PasswordHasher.verify(oldPassword, u.password)) {
            return new Op(false, "Old password is incorrect.");
        }
        // std::string::size() counts UTF-8 bytes
        if (Text.stdSize(newPassword) < 4) {
            return new Op(false, "New password must be at least 4 characters.");
        }
        return storePassword(u, newPassword, "Password changed successfully.");
    }

    private Op storePassword(User u, String newPassword, String successMessage) {
        String previous = u.password;
        u.password = PasswordHasher.hash(newPassword);
        if (!saveData()) {
            u.password = previous;
            return new Op(false, SAVE_FAILED);
        }
        return new Op(true, successMessage);
    }

    /** Accounts of one role registered with this email address (case-insensitive). */
    public synchronized List<String> findUserIdsByEmail(String role, String email) {
        String wanted = email.strip();
        List<String> ids = new ArrayList<>();
        if (wanted.isEmpty()) {
            return ids;
        }
        for (User u : data.users.values()) {
            if (u.role.equals(role) && u.email.strip().equalsIgnoreCase(wanted)) {
                ids.add(u.userId);
            }
        }
        return ids;
    }

    /**
     * Sets a forgotten password. Package-private on purpose: only {@link PasswordResetService} can reach it,
     * and it does so only with a verified one-time code.
     */
    synchronized Op applyPasswordReset(String userId, String role, String email, String newPassword) {
        if (!findUserIdsByEmail(role, email).contains(userId)) {
            return new Op(false, "That account is no longer available. Please start again.");
        }
        return storePassword(data.users.get(userId), newPassword,
                "Password reset successfully. Please login with the new password.");
    }

    // ---------------------------------------------------------------- delivery configuration

    public synchronized double getChargePerKg() {
        return data.chargePerKg;
    }

    public synchronized double getMaxWeightKg() {
        return data.maxWeightKg;
    }

    /** Saves both delivery settings; only a signed-in admin may do this. */
    public synchronized Op updateDeliveryConfig(String chargeText, String maxWeightText) {
        if (!adminSignedIn()) {
            return new Op(false, "Only a signed-in admin can change the delivery configuration.");
        }
        List<String> errors = new ArrayList<>();
        Validators.setting("Delivery charge per KG", chargeText, Validators.MAX_RATE).ifPresent(errors::add);
        Validators.setting("Maximum parcel weight", maxWeightText, Validators.MAX_WEIGHT_LIMIT)
                .ifPresent(errors::add);
        if (!errors.isEmpty()) {
            return new Op(false, String.join("\n", errors));
        }
        double oldCharge = data.chargePerKg;
        double oldMax = data.maxWeightKg;
        data.chargePerKg = Validators.parseDecimal(chargeText).orElseThrow();
        data.maxWeightKg = Validators.parseDecimal(maxWeightText).orElseThrow();
        if (!saveData()) {
            data.chargePerKg = oldCharge;
            data.maxWeightKg = oldMax;
            return new Op(false, SAVE_FAILED);
        }
        return new Op(true, "Delivery configuration saved. It applies to all new orders.");
    }

    public synchronized double calculateCharge(double weightKg) {
        return weightKg * data.chargePerKg;
    }

    // ---------------------------------------------------------------- orders

    /** Problems with the sender, receiver and weight, in the order the form shows them. */
    public synchronized List<String> validateOrder(Contact sender, Contact receiver, double weightKg) {
        List<String> errors = new ArrayList<>();
        validateContact("Sender", sender, errors);
        validateContact("Receiver", receiver, errors);
        Validators.weight(weightKg, data.maxWeightKg).ifPresent(errors::add);
        return errors;
    }

    private static void validateContact(String who, Contact c, List<String> errors) {
        Validators.name(who + " name", c.name()).ifPresent(errors::add);
        Validators.mobile(who + " phone", c.phone()).ifPresent(errors::add);
        Validators.address(who + " address", c.address()).ifPresent(errors::add);
    }

    /** Validates everything and prices the parcel with the saved admin settings. */
    public synchronized Placed placeOrder(String customerId, Contact sender, Contact receiver, double weightKg) {
        User customer = data.users.get(customerId);
        if (customer == null || !customer.role.equals("customer")) {
            return new Placed(false, "", "Only a registered customer can place an order.");
        }
        List<String> errors = validateOrder(sender, receiver, weightKg);
        if (!errors.isEmpty()) {
            return new Placed(false, "", String.join("\n", errors));
        }
        String trackingId = generateTrackingId();
        Order o = new Order();
        o.senderName = sender.name().strip();
        o.senderPhone = Validators.normalizeMobile(sender.phone());
        o.senderAddress = oneLine(sender.address());
        o.receiverName = receiver.name().strip();
        o.receiverPhone = Validators.normalizeMobile(receiver.phone());
        o.receiverAddress = oneLine(receiver.address());
        // the combined text keeps the existing tables, search and tracking views working
        o.fromDetails = o.senderName + ", " + o.senderPhone + ", " + o.senderAddress;
        o.toDetails = o.receiverName + ", " + o.receiverPhone + ", " + o.receiverAddress;
        o.status = "Placed";
        o.customerId = customerId;
        o.weightKg = weightKg;
        o.deliveryCharge = calculateCharge(weightKg);
        o.paymentMethod = "";
        o.paymentStatus = "";
        data.orders.put(trackingId, o);
        if (!saveData()) {
            data.orders.remove(trackingId);
            return new Placed(false, "", SAVE_FAILED);
        }
        String message = "Order placed successfully. Total delivery charge: "
                + Fmt.stdFixed(o.deliveryCharge, 3) + " TAKA\n"
                + "Please select a payment method from My Orders.";
        return new Placed(true, trackingId, message);
    }

    private static String oneLine(String text) {
        return text.strip().replaceAll("[\\r\\n]+", " ");
    }

    /** Saves a change made to one order; the change is undone if it cannot be written. */
    private Op commitOrder(String trackingId, Order before, String successMessage) {
        if (!saveData()) {
            data.orders.put(trackingId, before);
            return new Op(false, SAVE_FAILED);
        }
        return new Op(true, successMessage);
    }

    public Op approveOrder(String trackingId) {
        Order o = data.orders.get(trackingId);
        if (o != null && o.status.equals("Placed")) {
            Order before = o.copy();
            o.status = "Approved";
            return commitOrder(trackingId, before, "Order approved. Deliverymen can now accept it.");
        }
        return new Op(false, "Unable to approve the selected order.");
    }

    public Op acceptDelivery(String trackingId, String deliverymanId) {
        Order o = data.orders.get(trackingId);
        if (o == null) {
            return new Op(false, "Order not found.");
        }
        if (!o.status.equals("Approved") || !o.assignedDeliverymanId.isEmpty()) {
            return new Op(false, "This order has already been accepted or is not ready for delivery.");
        }
        Order before = o.copy();
        o.assignedDeliverymanId = deliverymanId;
        o.status = "Accepted";
        return commitOrder(trackingId, before,
                "Delivery accepted. This order is now visible only in your profile.");
    }


    /**
     * Quirk preserved: only the assigned-deliveryman match is checked. No forward-only state machine
     * and no check that {@code status} is one of the UI's values.
     */
    public Op updateDeliveryStatus(String trackingId, String deliverymanId, String status) {
        Order o = data.orders.get(trackingId);
        if (o != null && o.assignedDeliverymanId.equals(deliverymanId)) {
            Order before = o.copy();
            o.status = status;
            return commitOrder(trackingId, before, "Order " + trackingId + " marked as " + status + ".");
        }
        return new Op(false, "Invalid tracking ID or this order is not assigned to you.");
    }

    // ---------------------------------------------------------------- payment

    public Op setPaymentMethod(String trackingId, String customerId, String method,
                               String transactionId, String paymentMobile) {
        Order o = data.orders.get(trackingId);
        if (o == null) {
            return new Op(false, "Order not found.");
        }
        if (!o.customerId.equals(customerId)) {
            return new Op(false, "This order does not belong to you.");
        }
        if (!o.paymentMethod.isEmpty()) {
            return new Op(false, "Payment method has already been set for this order.");
        }
        boolean online = method.equals("bKash") || method.equals("Nagad") || method.equals("Rocket");
        if (!online && !method.equals("COD")) {
            return new Op(false, "Unknown payment method.");
        }
        if (online) {
            if (transactionId.isEmpty()) {
                return new Op(false, "Transaction ID is required for online payment.");
            }
            if (paymentMobile.isEmpty()) {
                return new Op(false, "Mobile number is required for online payment.");
            }
            Optional<String> problem = Validators.transactionId(transactionId);
            if (problem.isEmpty()) {
                problem = Validators.mobile("Payment mobile", paymentMobile);
            }
            if (problem.isPresent()) {
                return new Op(false, problem.get());
            }
            transactionId = transactionId.strip();
            paymentMobile = Validators.normalizeMobile(paymentMobile);
        } else {
            transactionId = "";
            paymentMobile = "";
        }
        Order before = o.copy();
        o.paymentMethod = method;
        o.transactionId = transactionId;
        o.paymentMobile = paymentMobile;
        String message;
        if (method.equals("COD")) {
            o.paymentStatus = "Pending";
            message = "Cash on Delivery selected. Payment is pending until delivery.";
        } else {
            o.paymentStatus = "Verification Pending";
            message = "Online payment submitted. Awaiting admin verification.";
        }
        return commitOrder(trackingId, before, message);
    }

    /**
     * Pays an order by card. The card is checked (Visa or Mastercard, Luhn, expiry, CVC) and charged
     * through the test-mode gateway. An approved card marks the order "Payment Done" at once; the card
     * number is never stored, only the gateway's reference is kept as the transaction ID.
     */
    public Op payByCard(String trackingId, String customerId, CardDetails card) {
        Order o = data.orders.get(trackingId);
        if (o == null) {
            return new Op(false, "Order not found.");
        }
        if (!o.customerId.equals(customerId)) {
            return new Op(false, "This order does not belong to you.");
        }
        if (!o.paymentMethod.isEmpty()) {
            return new Op(false, "Payment method has already been set for this order.");
        }
        Cards.CheckedCard checked;
        String ref;
        try {
            checked = Cards.check(card, YearMonth.now());
            ref = gateway.chargeCard(checked);
        } catch (Cards.InvalidCardException | SimulatedPaymentGateway.PaymentDeclinedException e) {
            return new Op(false, e.getMessage());
        }
        Order before = o.copy();
        o.paymentMethod = "Card";
        o.paymentStatus = "Payment Done";
        o.transactionId = ref;
        o.paymentMobile = "";
        return commitOrder(trackingId, before, "Card payment approved (" + checked.label() + ").\n"
                + "Payment Done. Reference: " + ref);
    }

    public Op markMoneyReceived(String trackingId, String deliverymanId) {
        Order o = data.orders.get(trackingId);
        if (o == null) {
            return new Op(false, "Order not found.");
        }
        if (!o.assignedDeliverymanId.equals(deliverymanId)) {
            return new Op(false, "This order is not assigned to you.");
        }
        if (!o.paymentMethod.equals("COD")) {
            return new Op(false, "Only COD orders can be marked as money received.");
        }
        if (!o.paymentStatus.equals("Pending")) {
            return new Op(false, "Payment status is not 'Pending'. Current status: " + o.paymentStatus);
        }
        Order before = o.copy();
        o.paymentStatus = "Money Received";
        return commitOrder(trackingId, before, "Marked as Money Received. Please submit the cash to admin.");
    }

    public Op submitCashToAdmin(String trackingId, String deliverymanId) {
        Order o = data.orders.get(trackingId);
        if (o == null) {
            return new Op(false, "Order not found.");
        }
        if (!o.assignedDeliverymanId.equals(deliverymanId)) {
            return new Op(false, "This order is not assigned to you.");
        }
        if (!o.paymentMethod.equals("COD")) {
            return new Op(false, "Only COD orders can be submitted as cash.");
        }
        if (!o.paymentStatus.equals("Money Received")) {
            return new Op(false, "Money must be marked as Received before submission. Current status: "
                    + o.paymentStatus);
        }
        Order before = o.copy();
        o.paymentStatus = "Submitted";
        return commitOrder(trackingId, before, "Cash submitted to admin. Awaiting admin acceptance.");
    }

    public Op acceptPayment(String trackingId) {
        Order o = data.orders.get(trackingId);
        if (o == null) {
            return new Op(false, "Order not found.");
        }
        String ps = o.paymentStatus;
        if (o.paymentMethod.equals("COD")) {
            if (!ps.equals("Submitted")) {
                return new Op(false, "COD cash has not been submitted by the deliveryman yet. Current status: " + ps);
            }
        } else {
            if (!ps.equals("Verification Pending")) {
                return new Op(false, "Online payment is not in 'Verification Pending' state. Current status: " + ps);
            }
        }
        Order before = o.copy();
        o.paymentStatus = "Payment Done";
        return commitOrder(trackingId, before, "Payment accepted and marked as 'Payment Done'.");
    }

    // ---------------------------------------------------------------- query helpers

    private List<OrderEntry> allEntries() {
        List<OrderEntry> list = new ArrayList<>();
        for (Map.Entry<String, Order> it : data.orders.entrySet()) {
            list.add(new OrderEntry(it.getKey(), it.getValue().copy()));
        }
        return list;
    }

    public List<OrderEntry> getPendingOrders() {
        List<OrderEntry> pending = new ArrayList<>();
        for (OrderEntry e : allEntries()) {
            if (e.order().status.equals("Placed")) {
                pending.add(e);
            }
        }
        return pending;
    }

    public List<OrderEntry> getAllOrdersSortedByStatus() {
        return bubbleSortOrdersByStatus(allEntries());
    }

    public List<OrderEntry> getCustomerOrders(String customerId) {
        List<OrderEntry> mine = new ArrayList<>();
        for (OrderEntry e : allEntries()) {
            if (e.order().customerId.equals(customerId)) {
                mine.add(e);
            }
        }
        return mine;
    }

    public List<OrderEntry> getDeliverymanOrdersSortedByStatus(String deliverymanId) {
        List<OrderEntry> assigned = new ArrayList<>();
        for (OrderEntry e : allEntries()) {
            if (e.order().assignedDeliverymanId.equals(deliverymanId)) {
                assigned.add(e);
            }
        }
        return bubbleSortOrdersByStatus(assigned);
    }

    public List<OrderEntry> getAvailableOrdersForDeliveryman() {
        List<OrderEntry> approved = new ArrayList<>();
        for (OrderEntry e : allEntries()) {
            if (e.order().status.equals("Approved") && e.order().assignedDeliverymanId.isEmpty()) {
                approved.add(e);
            }
        }
        return approved;
    }

    public Optional<OrderEntry> searchAllOrders(String trackingId) {
        List<OrderEntry> list = allEntries();
        int idx = linearSearchOrderByTrackingId(list, trackingId);
        return idx != -1 ? Optional.of(list.get(idx)) : Optional.empty();
    }

    public Optional<OrderEntry> searchCustomerOrders(String customerId, String trackingId) {
        List<OrderEntry> mine = getCustomerOrders(customerId);
        int idx = linearSearchOrderByTrackingId(mine, trackingId);
        return idx != -1 ? Optional.of(mine.get(idx)) : Optional.empty();
    }

    public Optional<OrderEntry> searchDeliveryOrders(String deliverymanId, String trackingId) {
        List<OrderEntry> mine = getDeliverymanOrdersSortedByStatus(deliverymanId);
        int idx = linearSearchOrderByTrackingId(mine, trackingId);
        return idx != -1 ? Optional.of(mine.get(idx)) : Optional.empty();
    }

    /** Look up one order by tracking ID without the role filters (used by the visual journey panel). */
    public Optional<OrderEntry> findOrderForDisplay(String trackingId) {
        Order o = data.orders.get(trackingId);
        return o == null ? Optional.empty() : Optional.of(new OrderEntry(trackingId, o.copy()));
    }
}

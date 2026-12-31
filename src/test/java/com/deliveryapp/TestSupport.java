package com.deliveryapp;

import com.deliveryapp.backend.DeliveryBackend;
import com.deliveryapp.backend.Results.Op;
import com.deliveryapp.backend.Results.Placed;
import com.deliveryapp.model.Contact;
import com.deliveryapp.model.User;
import com.deliveryapp.persistence.DataStore;

import java.nio.file.Path;
import java.util.Random;

/** Shared helpers. Every test uses a temporary data file; the real user data file is never touched. */
final class TestSupport {
    private TestSupport() {
    }

    static DeliveryBackend backend(Path dir) {
        return backend(dir, 42L);
    }

    static DeliveryBackend backend(Path dir, long seed) {
        DeliveryBackend b = new DeliveryBackend(new DataStore(dir, "\n"), new Random(seed));
        b.loadData();
        return b;
    }

    static final Contact SENDER = new Contact("Rajowan Biswas", "01711196925", "House 12, Road 5, Dhaka");
    static final Contact RECEIVER = new Contact("Karim Ahmed", "01812345678", "Mirpur 10, Dhaka");

    /** Creates the customer when needed, then places a valid order. */
    static Placed place(DeliveryBackend b, String customer, double kg) {
        if (b.getUser(customer).isEmpty()) {
            Op made = b.createUser(user("customer", customer, "pw"));
            if (!made.ok()) {
                throw new AssertionError(made.message());
            }
        }
        return b.placeOrder(customer, SENDER, RECEIVER, kg);
    }

    private static int serial;

    static void signInAdmin(DeliveryBackend b) {
        if (!b.hasAdmin()) {
            b.createUser(user("admin", "boss", "pw"));
        }
        if (!b.login("boss", "pw", "admin")) {
            throw new AssertionError("admin sign-in failed");
        }
    }

    static User user(String role, String id, String password) {
        User u = new User();
        u.role = role;
        u.userId = id;
        u.name = "Test Person";
        u.password = password;
        u.mobile = "01700000000";
        u.email = id + "@example.com";
        u.address = "Dhaka";
        u.nid = role.equals("deliveryman") ? String.valueOf(1234567890L + serial++) : "";
        return u;
    }
}

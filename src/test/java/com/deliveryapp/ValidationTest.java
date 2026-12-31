package com.deliveryapp;

import static org.junit.jupiter.api.Assertions.*;

import com.deliveryapp.backend.DeliveryBackend;
import com.deliveryapp.backend.Results.Placed;
import com.deliveryapp.model.Contact;
import com.deliveryapp.model.User;
import com.deliveryapp.validation.Validators;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The input rules and the acceptance table of the validation task. */
class ValidationTest {
    @TempDir
    Path dir;

    @ParameterizedTest
    @ValueSource(strings = {"Rajowan Biswas", "Md Rajowan Biswas", "Md. Rajowan", "A. K. M. Karim", "O'Neil",
            "Anne-Marie", "রাজওয়ান বিশ্বাস", "মোঃ করিম", "José"})
    void goodNames(String v) {
        assertTrue(Validators.name("Name", v).isEmpty(), v);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "***", "123456", "@@@", "Rajowan123", "R", "...", "-Karim", "Karim--Ali",
            "১২৩৪", "৳৳", "Ali@Home", "Иван", "=SUM(A1)"})
    void badNames(String v) {
        assertTrue(Validators.name("Name", v).isPresent(), v);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Rajowan123", "rajowan", "12345", "A"})
    void goodUserIds(String v) {
        assertTrue(Validators.userId(v).isEmpty(), v);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "rajowan@123", "rajowan_123", "rajowan 123", "রাজ", "abc-1", "১২৩"})
    void badUserIds(String v) {
        assertTrue(Validators.userId(v).isPresent(), v);
    }

    @ParameterizedTest
    @ValueSource(strings = {"01711196925", "01311196925", "01411196925", "01511196925", "01611196925",
            "01811196925", "01911196925", "+8801711196925"})
    void goodMobiles(String v) {
        assertTrue(Validators.mobile("Mobile", v).isEmpty(), v);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "1711196925", "01211196925", "01011196925", "0171119692", "017111969255",
            "0171119692a", "017-1119-6925", "8801711196925", "+880 1711196925", "12345", "০১৭১১১৯৬৯২৫"})
    void badMobiles(String v) {
        assertTrue(Validators.mobile("Mobile", v).isPresent(), v);
    }

    @ParameterizedTest
    @ValueSource(strings = {"rejowan@gmail.com", "user123@yahoo.com", "a.b+c@mail.example.co.uk"})
    void goodEmails(String v) {
        assertTrue(Validators.email(v).isEmpty(), v);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "invalid-email", "user@", "@gmail.com", "a b@gmail.com", "a@gmail", "a..b@x.com",
            ".a@x.com", "a.@x.com", "a@-x.com", "a@x.c"})
    void badEmails(String v) {
        assertTrue(Validators.email(v).isPresent(), v);
    }

    @ParameterizedTest
    @ValueSource(strings = {"House 12, Road 5, Dhaka", "Mirpur 10, Dhaka", "Dhaka",
            "Village: Sonapur, Union: Hat, Ward 3, Upazila: Savar, District: Dhaka-1340",
            "#12/A (2nd floor), Banani", "গ্রাম: সোনাপুর, ডাকঘর: ৭৪০০, জেলা: যশোর।", "ঢাকা"})
    void goodAddresses(String v) {
        assertTrue(Validators.address("Address", v).isEmpty(), v);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "***", "123456", "....", "aaaaaaa", "ab", "@#$%", "Dhaka @@", "=HYPERLINK(x)",
            "Road -------- 5", "12, 34"})
    void badAddresses(String v) {
        assertTrue(Validators.address("Address", v).isPresent(), v);
    }

    @Test
    void nidLengths() {
        for (String ok : new String[] {"1234567890", "1234567890123", "19901234567890123"}) {
            assertTrue(Validators.nid(ok).isEmpty(), ok);
        }
        for (String bad : new String[] {"", "123456789", "12345678901", "123456789012345678", "12345abcde",
                "1234-56789"}) {
            assertTrue(Validators.nid(bad).isPresent(), bad);
        }
    }

    @Test
    void weightText() {
        for (String ok : new String[] {"5", "15", "30", "2.5", "0.01", " 30.00 "}) {
            assertTrue(Validators.weightText(ok, 30).isEmpty(), ok);
        }
        for (String bad : new String[] {"", "abc", "0", "-5", "30.5", "100", "1e1", "NaN", "5kg", "1.234"}) {
            assertTrue(Validators.weightText(bad, 30).isPresent(), bad);
        }
        assertEquals("Maximum allowed parcel weight is 30 KG. Please reduce the parcel weight.",
                Validators.weightText("30.5", 30).orElseThrow());
    }

    @Test
    void backendRejectsInvalidSignupAndStoresNothing() {
        DeliveryBackend b = TestSupport.backend(dir);
        User u = TestSupport.user("customer", "rajowan_123", "pw");
        u.name = "***";
        u.mobile = "1711196925";
        u.email = "invalid-email";
        u.address = "***";
        assertEquals(java.util.List.of("name", "userId", "mobile", "email", "address"),
                java.util.List.copyOf(b.validateSignup(u).keySet()));
        assertFalse(b.createUser(u).ok());
        assertTrue(b.getUser("rajowan_123").isEmpty());
    }

    @Test
    void signupNormalisesMobileAndKeepsEmailAndNidUnique() {
        DeliveryBackend b = TestSupport.backend(dir);
        User a = TestSupport.user("deliveryman", "dmA", "pw");
        a.mobile = "+8801711196925";
        a.email = "same@example.com";
        assertTrue(b.createUser(a).ok());
        assertEquals("01711196925", b.getUser("dmA").orElseThrow().mobile);

        User dup = TestSupport.user("deliveryman", "dmB", "pw");
        dup.email = "SAME@example.com";
        dup.nid = a.nid;
        assertEquals(java.util.Set.of("email", "nid"), b.validateSignup(dup).keySet());
        // the same person may also hold a customer account with that email
        User customer = TestSupport.user("customer", "custA", "pw");
        customer.email = "same@example.com";
        assertTrue(b.createUser(customer).ok());
    }

    @Test
    void orderRules() {
        DeliveryBackend b = TestSupport.backend(dir);
        TestSupport.place(b, "c1", 5);
        Contact badReceiver = new Contact("Karim Ahmed", "12345", "Mirpur 10, Dhaka");
        Placed p = b.placeOrder("c1", TestSupport.SENDER, badReceiver, 5);
        assertFalse(p.ok());
        assertTrue(p.message().startsWith("Receiver phone"), p.message());
        assertFalse(b.placeOrder("c1", new Contact("", "", ""), TestSupport.RECEIVER, 5).ok());
        assertFalse(b.placeOrder("nobody", TestSupport.SENDER, TestSupport.RECEIVER, 5).ok());
        for (double kg : new double[] {0, -5, 30.5, 100, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertFalse(b.placeOrder("c1", TestSupport.SENDER, TestSupport.RECEIVER, kg).ok(), "" + kg);
        }
        assertEquals(1, b.getAllOrdersSortedByStatus().size(), "nothing invalid was stored");
        assertTrue(TestSupport.place(b, "c1", 30).ok());
    }

    @Test
    void adminSettingsApplyImmediatelyAndSurviveRestart() {
        DeliveryBackend b = TestSupport.backend(dir);
        assertEquals(30.0, b.getMaxWeightKg());
        TestSupport.signInAdmin(b);
        assertTrue(b.updateDeliveryConfig("60", "10.5").ok());
        assertFalse(TestSupport.place(b, "c1", 11).ok());
        Placed p = TestSupport.place(b, "c1", 10.5);
        assertEquals(630.0, b.searchAllOrders(p.trackingId()).orElseThrow().order().deliveryCharge);
        for (String bad : new String[] {"", "abc", "0", "-1", "100001", "NaN"}) {
            assertFalse(b.updateDeliveryConfig(bad, "20").ok(), bad);
            assertFalse(b.updateDeliveryConfig("20", bad).ok(), bad);
        }
        DeliveryBackend again = TestSupport.backend(dir);
        assertEquals(60.0, again.getChargePerKg());
        assertEquals(10.5, again.getMaxWeightKg());
    }

    @Test
    void onlyASignedInAdminCanChangeSettings() {
        DeliveryBackend b = TestSupport.backend(dir);
        assertFalse(b.updateDeliveryConfig("60", "20").ok(), "nobody signed in");
        TestSupport.signInAdmin(b);
        b.logout();
        assertFalse(b.updateDeliveryConfig("60", "20").ok(), "signed out");
        for (String role : new String[] {"customer", "deliveryman"}) {
            b.createUser(TestSupport.user(role, role + "1", "pw"));
            assertTrue(b.login(role + "1", "pw", role));
            assertFalse(b.updateDeliveryConfig("60", "20").ok(), role);
        }
        assertFalse(b.login("boss", "wrong", "admin"));
        assertFalse(b.updateDeliveryConfig("60", "20").ok(), "failed admin login gives no rights");
        assertEquals(50.0, b.getChargePerKg());
        assertEquals(30.0, b.getMaxWeightKg());
    }
}

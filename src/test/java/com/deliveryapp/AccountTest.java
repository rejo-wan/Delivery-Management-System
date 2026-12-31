package com.deliveryapp;

import static org.junit.jupiter.api.Assertions.*;

import com.deliveryapp.backend.DeliveryBackend;
import com.deliveryapp.backend.Results.Op;
import com.deliveryapp.model.User;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AccountTest {
    @TempDir
    Path dir;

    @Test
    void firstRunHasNoSeededAccounts() {
        DeliveryBackend b = TestSupport.backend(dir);
        assertFalse(b.hasAdmin());
        assertFalse(b.login("admin", "admin", "admin"));
        assertTrue(java.nio.file.Files.exists(dir.resolve("users.csv")), "first run creates the CSV files");
    }

    @Test
    void createsAllThreeRoles() {
        DeliveryBackend b = TestSupport.backend(dir);
        Op a = b.createUser(TestSupport.user("admin", "boss", "pw"));
        Op c = b.createUser(TestSupport.user("customer", "cust", "pw"));
        Op d = b.createUser(TestSupport.user("deliveryman", "dm", "pw"));
        assertTrue(a.ok());
        assertEquals("admin account created successfully. Please login now.", a.message());
        assertEquals("customer account created successfully. Please login now.", c.message());
        assertEquals("deliveryman account created successfully. Please login now.", d.message());
        assertTrue(b.hasAdmin());
    }

    @Test
    void idsAreUniqueAcrossRoles() {
        DeliveryBackend b = TestSupport.backend(dir);
        assertTrue(b.createUser(TestSupport.user("customer", "same", "pw")).ok());
        Op dup = b.createUser(TestSupport.user("deliveryman", "same", "pw"));
        assertFalse(dup.ok());
        assertEquals("User ID already exists.", dup.message());
    }

    @Test
    void secondAdminIsBlockedBeforeDuplicateIdCheck() {
        DeliveryBackend b = TestSupport.backend(dir);
        b.createUser(TestSupport.user("admin", "boss", "pw"));
        Op second = b.createUser(TestSupport.user("admin", "boss", "pw")); // same id too
        assertFalse(second.ok());
        assertEquals("Only one admin account is allowed.", second.message());
    }

    @Test
    void missingFieldsAndMissingNid() {
        DeliveryBackend b = TestSupport.backend(dir);
        User u = TestSupport.user("customer", "x", "pw");
        u.email = "";
        assertEquals("Email is required.", b.createUser(u).message());
        User dm = TestSupport.user("deliveryman", "dm", "pw");
        dm.nid = "";
        Op r = b.createUser(dm);
        assertFalse(r.ok());
        assertEquals("NID number is required for deliveryman signup.", r.message());
        // a customer needs an address but no NID
        User c = TestSupport.user("customer", "c2", "pw");
        c.address = "";
        assertEquals("Address is required.", b.createUser(c).message());
        c.address = "Mirpur 10, Dhaka";
        c.nid = "";
        assertTrue(b.createUser(c).ok());
    }

    @Test
    void signupDoesNotApplyFourCharacterMinimum() {
        DeliveryBackend b = TestSupport.backend(dir);
        assertTrue(b.createUser(TestSupport.user("customer", "short", "a")).ok());
        assertTrue(b.login("short", "a", "customer"));
    }

    @Test
    void loginMatchesIdPasswordAndRoleExactly() {
        DeliveryBackend b = TestSupport.backend(dir);
        b.createUser(TestSupport.user("customer", "Cust", "Secret"));
        assertTrue(b.login("Cust", "Secret", "customer"));
        assertFalse(b.login("cust", "Secret", "customer"), "ID is case-sensitive");
        assertFalse(b.login("Cust", "secret", "customer"), "password is case-sensitive");
        assertFalse(b.login("Cust", "Secret", "deliveryman"), "wrong portal/role");
        assertFalse(b.login("Cust", "Secret ", "customer"), "password is not trimmed");
    }

    @Test
    void changePasswordRules() {
        DeliveryBackend b = TestSupport.backend(dir);
        b.createUser(TestSupport.user("customer", "c", "oldpw"));
        assertEquals("User not found.", b.changePassword("nobody", "x", "abcd").message());
        assertEquals("Old password is incorrect.", b.changePassword("c", "bad", "abcd").message());
        assertEquals("New password must be at least 4 characters.", b.changePassword("c", "oldpw", "abc").message());
        Op ok = b.changePassword("c", "oldpw", "abcd");
        assertTrue(ok.ok());
        assertEquals("Password changed successfully.", ok.message());
        assertTrue(b.login("c", "abcd", "customer"));
        assertFalse(b.login("c", "oldpw", "customer"));
    }

    @Test
    void minimumPasswordLengthCountsUtf8BytesLikeStdStringSize() {
        DeliveryBackend b = TestSupport.backend(dir);
        b.createUser(TestSupport.user("customer", "c", "oldpw"));
        // two Bengali letters = 6 UTF-8 bytes, so std::string::size() >= 4 and the source accepts it
        assertTrue(b.changePassword("c", "oldpw", "আম").ok());
    }

    @Test
    void accountsSurviveRestart() {
        DeliveryBackend b = TestSupport.backend(dir);
        User dm = TestSupport.user("deliveryman", "dm", "pw");
        b.createUser(dm);
        DeliveryBackend again = TestSupport.backend(dir);
        assertTrue(again.login("dm", "pw", "deliveryman"));
        assertEquals(dm.nid, again.getUser("dm").orElseThrow().nid);
    }
}

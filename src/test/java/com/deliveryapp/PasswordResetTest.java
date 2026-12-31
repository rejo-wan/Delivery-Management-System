package com.deliveryapp;

import static org.junit.jupiter.api.Assertions.*;

import com.deliveryapp.backend.DeliveryBackend;
import com.deliveryapp.backend.PasswordResetService;
import com.deliveryapp.backend.PasswordResetService.Request;
import com.deliveryapp.backend.PasswordResetService.Verification;
import com.deliveryapp.mail.MailConfig;
import com.deliveryapp.mail.MailException;
import com.deliveryapp.model.User;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordResetTest {
    @TempDir
    Path dir;

    private final FakeMail mail = new FakeMail();
    private final TestClock clock = new TestClock();

    private DeliveryBackend backendWith(String role, String id, String email) {
        DeliveryBackend b = TestSupport.backend(dir);
        User u = TestSupport.user(role, id, "oldpass1");
        u.email = email;
        assertTrue(b.createUser(u).ok());
        return b;
    }

    private PasswordResetService service(DeliveryBackend b, String role) {
        return new PasswordResetService(b, role, mail, clock);
    }

    private static String wrong(String code) {
        return code.equals("000000") ? "000001" : "000000";
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin", "customer", "deliveryman"})
    void fullResetForEveryRole(String role) throws IOException {
        DeliveryBackend b = backendWith(role, role + "1", role + "@example.com");
        PasswordResetService s = service(b, role);
        Request r = s.requestCode("  " + role.toUpperCase() + "@Example.com ");
        assertTrue(r.ok(), r.message());
        assertEquals(PasswordResetService.SENT_MESSAGE, r.message());
        assertEquals(60, r.resendInSeconds());
        assertEquals(clock.millis() + 300_000, r.expiresAtMillis());
        assertEquals(role + "@example.com", mail.to);
        assertEquals("Delivery Management System - Password Reset OTP", mail.subject);
        String code = mail.code();
        assertTrue(mail.html.contains(code) && mail.html.contains("Do not share") && mail.html.contains("5 minutes")
                && mail.html.contains("Test Person") && mail.html.contains("Security warning"));
        String store = Files.readString(dir.resolve("password_resets.csv"));
        assertFalse(store.contains("," + code + ","), "code is never stored in plain text");
        assertFalse(store.contains("example.com"), "email is not copied into the code store");

        Verification v = s.verify(code);
        assertTrue(v.ok(), v.message());
        assertEquals(List.of(role + "1"), v.accounts());
        assertTrue(s.resetPassword(role + "1", "brandnew9", "brandnew9").ok());
        assertTrue(b.login(role + "1", "brandnew9", role));
        assertFalse(b.login(role + "1", "oldpass1", role));
        assertTrue(TestSupport.backend(dir).login(role + "1", "brandnew9", role), "stored in the CSV file");
        assertFalse(Files.readString(dir.resolve("users.csv")).contains("brandnew9"));
        assertFalse(s.resetPassword(role + "1", "another99", "another99").ok(), "one reset per code");
        assertFalse(s.verify(code).ok(), "code cannot be reused");
    }

    @Test
    void onlyTheMatchingAccountChanges() {
        DeliveryBackend b = backendWith("customer", "c1", "me@example.com");
        User other = TestSupport.user("customer", "c2", "oldpass1");
        b.createUser(other);
        User dm = TestSupport.user("deliveryman", "d1", "oldpass1");
        dm.email = "me@example.com";
        assertTrue(b.createUser(dm).ok());
        PasswordResetService s = service(b, "customer");
        s.requestCode("me@example.com");
        assertEquals(List.of("c1"), s.verify(mail.code()).accounts());
        assertFalse(s.resetPassword("c2", "brandnew9", "brandnew9").ok());
        assertFalse(s.resetPassword("d1", "brandnew9", "brandnew9").ok());
        assertTrue(s.resetPassword("c1", "brandnew9", "brandnew9").ok());
        assertTrue(b.login("c2", "oldpass1", "customer"));
        assertTrue(b.login("d1", "oldpass1", "deliveryman"));
    }

    @Test
    void noPasswordChangeWithoutVerification() {
        DeliveryBackend b = backendWith("customer", "c1", "me@example.com");
        PasswordResetService s = service(b, "customer");
        assertFalse(s.resetPassword("c1", "brandnew9", "brandnew9").ok());
        s.requestCode("me@example.com");
        assertFalse(s.resetPassword("c1", "brandnew9", "brandnew9").ok());
        s.verify(wrong(mail.code()));
        assertFalse(s.resetPassword("c1", "brandnew9", "brandnew9").ok());
        assertTrue(b.login("c1", "oldpass1", "customer"));
    }

    @Test
    void verifiedSessionTimesOutAndPasswordRulesApply() {
        DeliveryBackend b = backendWith("customer", "c1", "me@example.com");
        PasswordResetService s = service(b, "customer");
        s.requestCode("me@example.com");
        assertTrue(s.verify(mail.code()).ok());
        assertFalse(s.resetPassword("c1", "short1", "short1").ok());
        assertFalse(s.resetPassword("c1", "onlyletters", "onlyletters").ok());
        assertFalse(s.resetPassword("c1", "brandnew9", "different9").ok());
        clock.advance(Duration.ofMinutes(11));
        assertFalse(s.resetPassword("c1", "brandnew9", "brandnew9").ok());
        assertTrue(b.login("c1", "oldpass1", "customer"));
    }

    @Test
    void incorrectCodesLockAfterFiveAttempts() {
        DeliveryBackend b = backendWith("customer", "c1", "me@example.com");
        PasswordResetService s = service(b, "customer");
        s.requestCode("me@example.com");
        String code = mail.code();
        assertEquals("Incorrect code. 4 attempts left.", s.verify(wrong(code)).message());
        for (int i = 0; i < 3; i++) {
            assertFalse(s.verify(wrong(code)).needNewCode());
        }
        Verification fifth = s.verify(wrong(code));
        assertTrue(fifth.needNewCode());
        assertEquals("Too many incorrect attempts. Request a new code.", fifth.message());
        assertFalse(s.verify(code).ok(), "even the right code is refused once locked");
        assertEquals("Enter all 6 digits of the code.", s.verify("12").message());
    }

    @Test
    void codesExpireAfterFiveMinutes() {
        DeliveryBackend b = backendWith("customer", "c1", "me@example.com");
        PasswordResetService s = service(b, "customer");
        s.requestCode("me@example.com");
        clock.advance(Duration.ofMinutes(5));
        assertEquals("This code has expired. Request a new code.", s.verify(mail.code()).message());
        assertTrue(s.resend().ok());
        clock.advance(Duration.ofSeconds(299));
        assertTrue(s.verify(mail.code()).ok());
    }

    @Test
    void resendWaitsSixtySecondsAndCancelsTheOldCode() {
        DeliveryBackend b = backendWith("customer", "c1", "me@example.com");
        PasswordResetService s = service(b, "customer");
        s.requestCode("me@example.com");
        String first = mail.code();
        clock.advance(Duration.ofSeconds(59));
        Request early = s.resend();
        assertFalse(early.ok());
        assertEquals(1, early.resendInSeconds());
        assertEquals(1, mail.sent);
        clock.advance(Duration.ofSeconds(1));
        assertTrue(s.resend().ok());
        String second = mail.code();
        assertEquals(2, mail.sent);
        if (!first.equals(second)) {
            assertFalse(s.verify(first).ok());
        }
        assertTrue(s.verify(second).ok());
    }

    @Test
    void multipleRequestsAreLimitedPerHourEvenAfterRestart() {
        DeliveryBackend b = backendWith("customer", "c1", "me@example.com");
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 5; i++) {
            assertTrue(service(b, "customer").requestCode("me@example.com").ok());
            codes.add(mail.code());
            clock.advance(Duration.ofSeconds(61));
        }
        assertTrue(codes.size() >= 4, "codes differ");
        Request sixth = service(TestSupport.backend(dir), "customer").requestCode("me@example.com");
        assertEquals(5, mail.sent);
        assertTrue(sixth.message().startsWith("Too many codes"), sixth.message());
        clock.advance(Duration.ofHours(1));
        assertTrue(service(b, "customer").requestCode("me@example.com").ok());
        assertEquals(6, mail.sent);
    }

    @Test
    void asecondVisitWithinTheCooldownCanUseTheCodeAlreadySent() {
        DeliveryBackend b = backendWith("customer", "c1", "me@example.com");
        service(b, "customer").requestCode("me@example.com");
        PasswordResetService reopened = service(b, "customer");
        Request r = reopened.requestCode("me@example.com");
        assertTrue(r.ok());
        assertEquals(1, mail.sent);
        assertTrue(reopened.verify(mail.code()).ok());
    }

    @Test
    void unregisteredEmailLooksTheSameButReceivesNothing() {
        DeliveryBackend b = backendWith("customer", "c1", "me@example.com");
        PasswordResetService s = service(b, "customer");
        Request r = s.requestCode("stranger@example.com");
        assertTrue(r.ok());
        assertEquals(PasswordResetService.SENT_MESSAGE, r.message());
        assertEquals(0, mail.sent);
        assertEquals(1, mail.checks);
        assertEquals("Incorrect code. 4 attempts left.", s.verify("123456").message());
        assertFalse(s.resetPassword("c1", "brandnew9", "brandnew9").ok());
        // registered only as a customer: the admin portal treats it as unknown
        assertTrue(service(b, "admin").requestCode("me@example.com").ok());
        assertEquals(0, mail.sent);
    }

    @Test
    void mailProblemsAreReportedAndDoNotBlockARetry() {
        DeliveryBackend b = backendWith("customer", "c1", "me@example.com");
        PasswordResetService s = service(b, "customer");
        mail.failure = "No internet connection.";
        for (String address : new String[] {"me@example.com", "stranger@example.com"}) {
            Request r = s.requestCode(address);
            assertFalse(r.ok());
            assertEquals("No internet connection.", r.message());
        }
        mail.failure = null;
        assertTrue(s.requestCode("me@example.com").ok());
        assertEquals("Enter a valid email address (example: name@gmail.com).",
                s.requestCode("nonsense").message());
    }

    @Test
    void storageFailureIsReported() throws IOException {
        DeliveryBackend b = backendWith("customer", "c1", "me@example.com");
        Files.createDirectory(dir.resolve("password_resets.csv"));
        Request r = service(b, "customer").requestCode("me@example.com");
        assertFalse(r.ok());
        assertTrue(r.message().startsWith("The data folder could not be"), r.message());
        assertEquals(0, mail.sent);
    }

    @Test
    void failedPasswordSaveKeepsTheOldPasswordAndAllowsRetry() throws IOException {
        DeliveryBackend b = backendWith("customer", "c1", "me@example.com");
        PasswordResetService s = service(b, "customer");
        s.requestCode("me@example.com");
        assertTrue(s.verify(mail.code()).ok());
        Path block = Files.createDirectory(dir.resolve("users.csv.tmp"));
        Path inside = Files.writeString(block.resolve("x"), "x");
        assertFalse(s.resetPassword("c1", "brandnew9", "brandnew9").ok());
        assertTrue(b.login("c1", "oldpass1", "customer"));
        Files.delete(inside);
        Files.delete(block);
        assertTrue(s.resetPassword("c1", "brandnew9", "brandnew9").ok());
    }

    @Test
    void oldAccountsSharingAnEmailLetTheOwnerChoose() throws IOException {
        Files.writeString(dir.resolve("users.csv"), "user_id,name,password,role,mobile,email,address,nid\n"
                + "a,A,pw,customer,,same@x.com,,\nb,B,pw,customer,,Same@x.com,,\n");
        DeliveryBackend b = TestSupport.backend(dir);
        PasswordResetService s = service(b, "customer");
        s.requestCode("same@x.com");
        assertEquals(List.of("a", "b"), s.verify(mail.code()).accounts());
        assertTrue(s.resetPassword("b", "brandnew9", "brandnew9").ok());
        assertTrue(b.login("a", "pw", "customer"));
        assertTrue(b.login("b", "brandnew9", "customer"));
    }

    @Test
    void configurationComesOnlyFromTheEnvironment() throws MailException {
        MailException missing = assertThrows(MailException.class, () -> MailConfig.fromEnvironment(Map.of()));
        assertEquals(MailConfig.SETUP_HELP, missing.getMessage());
        assertThrows(MailException.class,
                () -> MailConfig.fromEnvironment(Map.of("GMAIL_SENDER_EMAIL", "a@gmail.com")));
        MailConfig c = MailConfig.fromEnvironment(
                Map.of("GMAIL_SENDER_EMAIL", " a@gmail.com ", "GMAIL_APP_PASSWORD", "abcd efgh ijkl mnop"));
        assertEquals("a@gmail.com", c.senderEmail());
        assertEquals("abcdefghijklmnop", c.appPassword());
        assertFalse(c.toString().contains("abcd"));
    }
}

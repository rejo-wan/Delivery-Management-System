package com.deliveryapp.backend;

import com.deliveryapp.backend.Results.Op;
import com.deliveryapp.mail.EmailService;
import com.deliveryapp.mail.MailException;
import com.deliveryapp.mail.MailSender;
import com.deliveryapp.mail.OtpEmail;
import com.deliveryapp.model.User;
import com.deliveryapp.validation.Validators;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The Forgot Password workflow for all three roles: request a code, verify it, set the new password.
 * One object handles one visit to the reset screens. Methods block (hashing, network), so call them away
 * from the user-interface thread.
 *
 * <p>An unregistered email gets the same screens and messages as a registered one: a code is created and the
 * mail server is contacted, but nothing is sent and verification can never succeed.</p>
 */
public final class PasswordResetService {
    public static final String SENT_MESSAGE = "If this email is registered for this account type, a 6-digit "
            + "code has been sent to it. Check your inbox and spam folder.";
    private static final String START_AGAIN = "This reset session has ended. Please start again.";
    private static final long NEW_PASSWORD_WINDOW_MS = 10 * 60 * 1000;
    public static final int MIN_PASSWORD_LENGTH = 8;

    /** Result of asking for a code. {@code ok} means the code screen should be shown. */
    public record Request(boolean ok, String message, long resendInSeconds, long expiresAtMillis) {
    }

    /** Result of checking a code; {@code accounts} lists whose password may now be changed. */
    public record Verification(boolean ok, String message, boolean needNewCode, List<String> accounts) {
    }

    private final DeliveryBackend backend;
    private final OtpService otps;
    private final MailSender mail;
    private final String role;

    private String email;
    private String sessionId;
    private long expiresAt;
    /** Set only after a correct code; the password cannot be changed without it. */
    private List<String> verifiedAccounts = List.of();
    private long verifiedUntil;

    public PasswordResetService(DeliveryBackend backend, String role) {
        this(backend, role, new EmailService(), Clock.systemUTC());
    }

    public PasswordResetService(DeliveryBackend backend, String role, MailSender mail, Clock clock) {
        this.backend = backend;
        this.role = role;
        this.mail = mail;
        this.otps = new OtpService(backend.store(), clock);
    }

    public synchronized Request requestCode(String address) {
        Optional<String> problem = Validators.email(address);
        if (problem.isPresent()) {
            return new Request(false, problem.get(), 0, 0);
        }
        email = address.strip();
        sessionId = null;
        verifiedAccounts = List.of();
        return send();
    }

    public synchronized Request resend() {
        if (email == null || sessionId == null) {
            return new Request(false, START_AGAIN, 0, 0);
        }
        return send();
    }

    private Request send() {
        String key = OtpService.accountKey(role, email);
        try {
            OtpService.SendCheck check = otps.checkSend(key);
            if (!check.allowed()) {
                String message = check.hourlyLimit()
                        ? "Too many codes have been requested. Try again in " + minutes(check.waitSeconds()) + "."
                        : "A code was requested moments ago. You can ask for a new one in "
                        + check.waitSeconds() + " seconds.";
                if (sessionId == null && check.activeSessionId() != null) {
                    // let the owner of the mailbox type the code that is already on its way
                    sessionId = check.activeSessionId();
                    expiresAt = check.activeExpiresAt();
                    return new Request(true, message + " Enter the code already sent.",
                            check.hourlyLimit() ? 0 : check.waitSeconds(), expiresAt);
                }
                return new Request(false, message, check.waitSeconds(), expiresAt);
            }
            OtpService.Issued issued = otps.issue(key, sessionId);
            try {
                deliver(issued);
            } catch (MailException e) {
                otps.discard(issued);
                return new Request(false, e.getMessage(), 0, 0);
            }
            sessionId = issued.sessionId();
            expiresAt = issued.expiresAt();
            return new Request(true, SENT_MESSAGE, OtpService.RESEND_COOLDOWN.toSeconds(), expiresAt);
        } catch (OtpService.StorageException e) {
            return new Request(false, e.getMessage(), 0, 0);
        }
    }

    private void deliver(OtpService.Issued issued) throws MailException {
        List<String> accounts = backend.findUserIdsByEmail(role, email);
        if (accounts.isEmpty()) {
            mail.checkConnection(); // same configuration and network errors as a real send
            return;
        }
        Optional<User> user = backend.getUser(accounts.get(0));
        String name = accounts.size() == 1 && user.isPresent() ? user.get().name : "";
        String until = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH).withZone(ZoneId.systemDefault())
                .format(Instant.ofEpochMilli(issued.expiresAt()));
        OtpEmail message = OtpEmail.of(name, issued.code(), OtpService.VALIDITY.toMinutes(), until);
        // always the address stored on the account
        String to = user.map(u -> u.email.strip()).orElse(email);
        mail.send(to, message.subject(), message.text(), message.html());
    }

    private static String minutes(long seconds) {
        long m = (seconds + 59) / 60;
        return m + (m == 1 ? " minute" : " minutes");
    }

    public synchronized Verification verify(String code) {
        if (email == null || sessionId == null) {
            return new Verification(false, START_AGAIN, true, List.of());
        }
        String digits = code == null ? "" : code.strip();
        if (!digits.matches("[0-9]{6}")) {
            return new Verification(false, "Enter all 6 digits of the code.", false, List.of());
        }
        try {
            OtpService.Check check = otps.verify(sessionId, OtpService.accountKey(role, email), digits);
            switch (check.verdict()) {
                case CORRECT -> {
                    List<String> accounts = backend.findUserIdsByEmail(role, email);
                    if (!accounts.isEmpty()) {
                        verifiedAccounts = List.copyOf(accounts);
                        verifiedUntil = otps.now() + NEW_PASSWORD_WINDOW_MS;
                        return new Verification(true, "Code verified. Choose a new password.", false,
                                verifiedAccounts);
                    }
                    return new Verification(false, "Incorrect code. Request a new code.", true, List.of());
                }
                case INCORRECT -> {
                    return new Verification(false, "Incorrect code. " + check.attemptsLeft()
                            + (check.attemptsLeft() == 1 ? " attempt" : " attempts") + " left.", false, List.of());
                }
                case EXPIRED -> {
                    return new Verification(false, "This code has expired. Request a new code.", true, List.of());
                }
                case LOCKED -> {
                    return new Verification(false, "Too many incorrect attempts. Request a new code.", true,
                            List.of());
                }
                default -> {
                    return new Verification(false, "This code is no longer valid. Request a new code.", true,
                            List.of());
                }
            }
        } catch (OtpService.StorageException e) {
            return new Verification(false, e.getMessage(), false, List.of());
        }
    }

    /** Rules for a password chosen on the reset screen. */
    public static Optional<String> passwordProblem(String password, String confirmation) {
        if (password == null || password.isEmpty()) {
            return Optional.of("Enter a new password.");
        }
        if (password.length() < MIN_PASSWORD_LENGTH || password.length() > 128
                || password.codePoints().noneMatch(Character::isLetter)
                || password.codePoints().noneMatch(Character::isDigit)) {
            return Optional.of("Use at least " + MIN_PASSWORD_LENGTH
                    + " characters, including a letter and a number.");
        }
        if (!password.equals(confirmation)) {
            return Optional.of("The two passwords do not match.");
        }
        return Optional.empty();
    }

    public synchronized Op resetPassword(String userId, String password, String confirmation) {
        if (verifiedAccounts.isEmpty() || otps.now() > verifiedUntil) {
            verifiedAccounts = List.of();
            return new Op(false, "Verify a code first. " + START_AGAIN);
        }
        if (!verifiedAccounts.contains(userId)) {
            return new Op(false, "That account was not verified by this code.");
        }
        Optional<String> problem = passwordProblem(password, confirmation);
        if (problem.isPresent()) {
            return new Op(false, problem.get());
        }
        Op result = backend.applyPasswordReset(userId, role, email, password);
        if (result.ok()) {
            verifiedAccounts = List.of();
            try {
                otps.cancel(OtpService.accountKey(role, email));
            } catch (OtpService.StorageException ignored) {
                // the used code is already marked as used
            }
            sessionId = null;
        }
        return result;
    }
}

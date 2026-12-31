package com.deliveryapp.backend;

import com.deliveryapp.persistence.CsvCodec;
import com.deliveryapp.persistence.DataStore;
import com.deliveryapp.security.PasswordHasher;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * One-time codes: creation, storage and checking. Codes are stored only as salted hashes in
 * {@code password_resets.csv} next to the other data files, so limits also survive a restart.
 *
 * <p>Rules: 6 random digits; valid 5 minutes; 60 seconds between sends; at most 5 sends per account per
 * hour; at most 5 attempts per code; a new code cancels the previous one; a code works once.</p>
 */
public final class OtpService {
    public static final Duration VALIDITY = Duration.ofMinutes(5);
    public static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    public static final Duration LIMIT_WINDOW = Duration.ofHours(1);
    public static final int MAX_SENDS_PER_WINDOW = 5;
    public static final int MAX_ATTEMPTS = 5;
    static final String FILE_NAME = "password_resets.csv";
    private static final List<String> HEADER = List.of("session_id", "account_key", "otp_hash", "created_at",
            "expires_at", "attempts", "status");

    private enum Status { ACTIVE, USED, REPLACED, LOCKED }

    private static final class Entry {
        String session;
        String key;
        String hash;
        long created;
        long expires;
        int attempts;
        Status status;
    }

    /** The code store could not be read or written. */
    public static final class StorageException extends Exception {
        private static final long serialVersionUID = 1L;

        StorageException(String message) {
            super(message);
        }
    }

    /** A new code. {@code code} is handed to the mail sender and kept nowhere else. */
    public record Issued(String sessionId, String code, long createdAt, long expiresAt) {
    }

    /** Whether a new code may be sent now. */
    public record SendCheck(boolean allowed, long waitSeconds, boolean hourlyLimit, String activeSessionId,
                            long activeExpiresAt) {
    }

    public enum Verdict { CORRECT, INCORRECT, EXPIRED, LOCKED, NOT_ACTIVE }

    public record Check(Verdict verdict, int attemptsLeft) {
    }

    private final DataStore store;
    private final Path file;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public OtpService(DataStore store, Clock clock) {
        this.store = store;
        this.file = store.directory().resolve(FILE_NAME);
        this.clock = clock;
    }

    long now() {
        return clock.millis();
    }

    /** Identifier of an account without writing its email address into the code store. */
    static String accountKey(String role, String email) {
        String text = role + "|" + email.strip().toLowerCase(Locale.ROOT);
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public synchronized SendCheck checkSend(String key) throws StorageException {
        long now = now();
        List<Entry> mine = load().stream().filter(e -> e.key.equals(key)).toList();
        Entry latest = null;
        for (Entry e : mine) {
            if (latest == null || e.created >= latest.created) {
                latest = e;
            }
        }
        String active = latest != null && latest.status == Status.ACTIVE && latest.expires > now
                ? latest.session : null;
        long expires = active == null ? 0 : latest.expires;
        if (latest != null && now - latest.created < RESEND_COOLDOWN.toMillis()) {
            long wait = (RESEND_COOLDOWN.toMillis() - (now - latest.created) + 999) / 1000;
            return new SendCheck(false, wait, false, active, expires);
        }
        if (mine.size() >= MAX_SENDS_PER_WINDOW) {
            long oldest = mine.stream().mapToLong(e -> e.created).min().orElse(now);
            long wait = (LIMIT_WINDOW.toMillis() - (now - oldest) + 999) / 1000;
            return new SendCheck(false, wait, true, active, expires);
        }
        return new SendCheck(true, 0, false, active, expires);
    }

    /** Creates a code for the account, cancelling any earlier one. Reuses {@code sessionId} on resend. */
    public synchronized Issued issue(String key, String sessionId) throws StorageException {
        List<Entry> all = load();
        for (Entry e : all) {
            if (e.key.equals(key) && e.status == Status.ACTIVE) {
                e.status = Status.REPLACED;
            }
        }
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        Entry e = new Entry();
        if (sessionId == null) {
            byte[] id = new byte[16];
            random.nextBytes(id);
            sessionId = HexFormat.of().formatHex(id);
        }
        e.session = sessionId;
        e.key = key;
        e.hash = PasswordHasher.hash(code);
        e.created = now();
        e.expires = e.created + VALIDITY.toMillis();
        e.status = Status.ACTIVE;
        all.add(e);
        save(all);
        return new Issued(sessionId, code, e.created, e.expires);
    }

    /** Removes a code that could not be delivered, so it neither works nor counts against the limits. */
    public synchronized void discard(Issued issued) throws StorageException {
        List<Entry> all = load();
        all.removeIf(e -> e.session.equals(issued.sessionId()) && e.created == issued.createdAt());
        save(all);
    }

    /** Checks a code for one reset session; a correct code is used up immediately. */
    public synchronized Check verify(String sessionId, String key, String code) throws StorageException {
        List<Entry> all = load();
        Entry entry = null;
        for (Entry e : all) {
            if (e.session.equals(sessionId) && e.key.equals(key)
                    && (entry == null || e.created >= entry.created)) {
                entry = e;
            }
        }
        if (entry == null || entry.status == Status.USED || entry.status == Status.REPLACED) {
            return new Check(Verdict.NOT_ACTIVE, 0);
        }
        if (entry.status == Status.LOCKED) {
            return new Check(Verdict.LOCKED, 0);
        }
        if (now() >= entry.expires) {
            return new Check(Verdict.EXPIRED, 0);
        }
        entry.attempts++;
        boolean correct = PasswordHasher.verify(code, entry.hash);
        if (correct) {
            entry.status = Status.USED;
        } else if (entry.attempts >= MAX_ATTEMPTS) {
            entry.status = Status.LOCKED;
        }
        save(all); // the attempt is recorded before the answer is given
        if (correct) {
            return new Check(Verdict.CORRECT, 0);
        }
        int left = MAX_ATTEMPTS - entry.attempts;
        return new Check(left <= 0 ? Verdict.LOCKED : Verdict.INCORRECT, Math.max(0, left));
    }

    /** Cancels every outstanding code of the account (after a successful reset). */
    public synchronized void cancel(String key) throws StorageException {
        List<Entry> all = load();
        for (Entry e : all) {
            if (e.key.equals(key) && e.status == Status.ACTIVE) {
                e.status = Status.REPLACED;
            }
        }
        save(all);
    }

    /** Entries older than the limit window no longer matter and are dropped. */
    private List<Entry> load() throws StorageException {
        List<Entry> list = new ArrayList<>();
        if (!Files.exists(file)) {
            return list;
        }
        List<List<String>> rows;
        try {
            rows = CsvCodec.parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new StorageException("The data folder could not be read. Please try again.");
        }
        long oldest = now() - LIMIT_WINDOW.toMillis();
        for (List<String> r : rows) {
            if (r.size() < 7 || r.get(0).equals(HEADER.get(0))) {
                continue;
            }
            try {
                Entry e = new Entry();
                e.session = r.get(0);
                e.key = r.get(1);
                e.hash = r.get(2);
                e.created = Long.parseLong(r.get(3));
                e.expires = Long.parseLong(r.get(4));
                e.attempts = Integer.parseInt(r.get(5));
                e.status = Status.valueOf(r.get(6));
                if (e.created > oldest) {
                    list.add(e);
                }
            } catch (IllegalArgumentException damaged) {
                // a damaged line can never verify a code, so it is dropped
            }
        }
        return list;
    }

    private void save(List<Entry> entries) throws StorageException {
        List<List<String>> rows = new ArrayList<>();
        rows.add(HEADER);
        for (Entry e : entries) {
            rows.add(List.of(e.session, e.key, e.hash, Long.toString(e.created), Long.toString(e.expires),
                    Integer.toString(e.attempts), e.status.name()));
        }
        store.ensureDirectory();
        if (!store.write(file, rows)) {
            throw new StorageException("The data folder could not be written. Close any open CSV files and "
                    + "try again.");
        }
    }
}

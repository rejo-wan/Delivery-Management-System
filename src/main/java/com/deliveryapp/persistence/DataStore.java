package com.deliveryapp.persistence;

import com.deliveryapp.model.Order;
import com.deliveryapp.model.User;
import com.deliveryapp.util.Fmt;
import com.deliveryapp.validation.Validators;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * CSV persistence (DeliveryBackend::loadData / saveData). The application data is stored in three
 * plain CSV files that open directly in Excel / LibreOffice:
 * <ul>
 *   <li>{@code settings.csv} - {@code key,value} (currently {@code charge_per_kg})</li>
 *   <li>{@code users.csv}    - one row per account</li>
 *   <li>{@code orders.csv}   - one row per order</li>
 * </ul>
 * They live in {@code <user.home>/DeliveryManagementSystem/} (override with {@code -Ddelivery.data.dir}).
 *
 * <p>Behaviour kept from the original text-file store: map ordering of rows, field escaping and lenient
 * legacy short records. If no CSV exists yet but an old {@code delivery_data.txt} is found in the same
 * folder, its contents are imported once (the old file is left untouched).</p>
 *
 * <p>Data safety: rows that cannot be understood are written back unchanged, and if a file exists but
 * cannot be read completely, nothing is saved at all, so existing records are never replaced by less.</p>
 */
public final class DataStore {
    public static final String DIR_NAME = "DeliveryManagementSystem";
    public static final String SETTINGS_FILE = "settings.csv";
    public static final String USERS_FILE = "users.csv";
    public static final String ORDERS_FILE = "orders.csv";
    /** Name of the pre-CSV pipe-separated file; only read for the one-time import. */
    public static final String LEGACY_FILE_NAME = "delivery_data.txt";
    /** System property that relocates the data directory (used by tests and for troubleshooting). */
    public static final String DIR_PROPERTY = "delivery.data.dir";

    static final List<String> SETTINGS_HEADER = List.of("key", "value");
    static final List<String> USERS_HEADER = List.of("user_id", "name", "password", "role", "mobile",
            "email", "address", "nid");
    static final List<String> ORDERS_HEADER = List.of("tracking_id", "from", "to", "status", "customer_id",
            "weight_kg", "delivery_charge", "deliveryman_id", "payment_method", "payment_status",
            "transaction_id", "payment_mobile", "sender_name", "sender_phone", "sender_address",
            "receiver_name", "receiver_phone", "receiver_address");

    public enum LoadOutcome { LOADED, CREATED_NEW_FILE, IMPORTED_FROM_TEXT, READ_FAILED }

    private final Path dir;
    private final String lineSeparator;
    /** Set when existing data could not be read; saving is refused until a later load succeeds. */
    private boolean writeBlocked;

    public DataStore(Path dir) {
        this(dir, System.lineSeparator());
    }

    public DataStore(Path dir, String lineSeparator) {
        this.dir = dir;
        this.lineSeparator = lineSeparator;
    }

    /** Folder that holds the CSV files. */
    public static Path defaultDir() {
        String override = System.getProperty(DIR_PROPERTY);
        return (override != null && !override.isBlank())
                ? Paths.get(override)
                : Paths.get(System.getProperty("user.home"), DIR_NAME);
    }

    public Path directory() {
        return dir;
    }

    public Path settingsFile() {
        return dir.resolve(SETTINGS_FILE);
    }

    public Path usersFile() {
        return dir.resolve(USERS_FILE);
    }

    public Path ordersFile() {
        return dir.resolve(ORDERS_FILE);
    }

    public Path legacyFile() {
        return dir.resolve(LEGACY_FILE_NAME);
    }

    /** The C++ constructor calls QDir().mkpath(dataDir); failure is silent there as well. */
    public void ensureDirectory() {
        try {
            Files.createDirectories(dir.toAbsolutePath());
        } catch (IOException ignored) {
            // QDir::mkpath result is ignored in the source
        }
    }

    // ------------------------------------------------------------------ save

    /** Writes all three files; false when anything could not be written. */
    public boolean save(DeliveryData data) {
        if (writeBlocked) {
            return false;
        }
        ensureDirectory();

        List<List<String>> settings = new ArrayList<>();
        settings.add(SETTINGS_HEADER);
        settings.add(List.of("charge_per_kg", Validators.plain(data.chargePerKg)));
        settings.add(List.of("max_weight_kg", Validators.plain(data.maxWeightKg)));
        settings.addAll(data.otherSettings.values());

        List<List<String>> users = new ArrayList<>();
        users.add(USERS_HEADER);
        for (Map.Entry<String, User> it : data.users.entrySet()) {
            User u = it.getValue();
            users.add(List.of(
                    DataCodec.escapeField(it.getKey()),
                    DataCodec.escapeField(u.name),
                    DataCodec.escapeField(u.password),
                    DataCodec.escapeField(u.role),
                    PhoneText.protect(DataCodec.escapeField(u.mobile)),
                    DataCodec.escapeField(u.email),
                    DataCodec.escapeField(u.address),
                    PhoneText.protect(DataCodec.escapeField(u.nid))));
        }
        users.addAll(data.unreadUsers);

        List<List<String>> orders = new ArrayList<>();
        orders.add(ORDERS_HEADER);
        for (Map.Entry<String, Order> it : data.orders.entrySet()) {
            Order o = it.getValue();
            orders.add(List.of(
                    DataCodec.escapeField(it.getKey()),
                    DataCodec.escapeField(o.fromDetails),
                    DataCodec.escapeField(o.toDetails),
                    DataCodec.escapeField(o.status),
                    DataCodec.escapeField(o.customerId),
                    Validators.plain(o.weightKg),
                    Validators.plain(o.deliveryCharge),
                    DataCodec.escapeField(o.assignedDeliverymanId),
                    DataCodec.escapeField(o.paymentMethod),
                    DataCodec.escapeField(o.paymentStatus),
                    DataCodec.escapeField(o.transactionId),
                    PhoneText.protect(DataCodec.escapeField(o.paymentMobile)),
                    DataCodec.escapeField(o.senderName),
                    PhoneText.protect(DataCodec.escapeField(o.senderPhone)),
                    DataCodec.escapeField(o.senderAddress),
                    DataCodec.escapeField(o.receiverName),
                    PhoneText.protect(DataCodec.escapeField(o.receiverPhone)),
                    DataCodec.escapeField(o.receiverAddress)));
        }
        orders.addAll(data.unreadOrders);

        return write(settingsFile(), settings) && write(usersFile(), users) && write(ordersFile(), orders);
    }

    /** Replaces one file atomically (temporary file, then rename). */
    public boolean write(Path target, List<List<String>> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append(CsvCodec.BOM);
        for (List<String> row : rows) {
            sb.append(CsvCodec.row(row)).append(lineSeparator);
        }
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        try {
            Files.write(tmp, sb.toString().getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException e) {
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException ignored) {
                // nothing more to do
            }
            return false;
        }
    }

    // ------------------------------------------------------------------ load

    /** The three record lists of a data set, header rows already removed. */
    private static final class Records {
        final List<List<String>> settings = new ArrayList<>();
        final List<List<String>> users = new ArrayList<>();
        final List<List<String>> orders = new ArrayList<>();
    }

    public LoadOutcome load(DeliveryData data) {
        data.reset();
        writeBlocked = false;

        boolean csvPresent = Files.exists(settingsFile()) || Files.exists(usersFile()) || Files.exists(ordersFile());
        if (!csvPresent) {
            if (Files.exists(legacyFile())) {
                Records legacy = readLegacy();
                if (legacy == null) {
                    writeBlocked = true;
                    return LoadOutcome.READ_FAILED;
                }
                apply(legacy, data);
                return save(data) ? LoadOutcome.IMPORTED_FROM_TEXT : LoadOutcome.READ_FAILED;
            }
            return save(data) ? LoadOutcome.CREATED_NEW_FILE : LoadOutcome.READ_FAILED;
        }

        Records rec = new Records();
        boolean ok = readCsv(settingsFile(), "key", rec.settings)
                & readCsv(usersFile(), "user_id", rec.users)
                & readCsv(ordersFile(), "tracking_id", rec.orders);
        if (!ok) {
            writeBlocked = true;
            return LoadOutcome.READ_FAILED;
        }

        apply(rec, data);
        return LoadOutcome.LOADED;
    }

    /** Reads one CSV file. A missing file is an empty section; false means it exists but is unusable. */
    private static boolean readCsv(Path file, String headerKey, List<List<String>> into) {
        if (!Files.exists(file)) {
            return true;
        }
        String text;
        try {
            text = decodeUtf8(Files.readAllBytes(file));
        } catch (IOException e) {
            return false;
        }
        if (!CsvCodec.hasBalancedQuotes(text)) {
            return false;
        }
        boolean first = true;
        for (List<String> row : CsvCodec.parse(text)) {
            if (first && !row.isEmpty() && row.get(0).trim().equalsIgnoreCase(headerKey)) {
                first = false;
                continue; // header row
            }
            first = false;
            into.add(row);
        }
        return true;
    }

    /** Parses the pre-CSV pipe-separated file; null when it cannot be read. */
    private Records readLegacy() {
        String text;
        try {
            text = decodeUtf8(Files.readAllBytes(legacyFile()));
        } catch (IOException e) {
            return null;
        }
        Records rec = new Records();
        String section = "";
        for (String line : DataCodec.readLines(text)) {
            if (line.equals("SETTINGS") || line.equals("USERS") || line.equals("ORDERS")
                    || line.equals("DELIVERY_ORDERS")) {
                section = line;
                continue;
            }
            if (line.isEmpty()) {
                continue;
            }
            List<String> tokens = DataCodec.splitLine(line);
            switch (section) {
                case "SETTINGS" -> rec.settings.add(tokens);
                case "USERS" -> rec.users.add(tokens);
                case "ORDERS" -> rec.orders.add(tokens);
                default -> { } // obsolete DELIVERY_ORDERS section and stray text are ignored
            }
        }
        return rec;
    }

    private static void apply(Records rec, DeliveryData data) {
        for (List<String> tokens : rec.settings) {
            if (tokens.size() >= 2 && tokens.get(0).equals("charge_per_kg")) {
                data.chargePerKg = setting(tokens.get(1), Validators.MAX_RATE, DeliveryData.DEFAULT_CHARGE_PER_KG);
            } else if (tokens.size() >= 2 && tokens.get(0).equals("max_weight_kg")) {
                data.maxWeightKg = setting(tokens.get(1), Validators.MAX_WEIGHT_LIMIT,
                        DeliveryData.DEFAULT_MAX_WEIGHT_KG);
            } else if (!tokens.isEmpty()) {
                data.otherSettings.put(tokens.get(0), tokens);
            }
        }
        for (List<String> tokens : rec.users) {
            User user = new User();
            if (tokens.size() >= 8) {
                user.userId = tokens.get(0);
                user.name = tokens.get(1);
                user.password = tokens.get(2);
                user.role = tokens.get(3);
                user.mobile = phone(tokens.get(4), data);
                user.email = tokens.get(5);
                user.address = tokens.get(6);
                user.nid = PhoneText.unwrap(tokens.get(7));
                data.upgradeNeeded |= PhoneText.unwrap(tokens.get(7)).equals(tokens.get(7))
                        && tokens.get(7).matches("[0-9]+");
            } else if (tokens.size() >= 3) {
                // legacy three-field user: id,password,role
                user.userId = tokens.get(0);
                user.name = tokens.get(0);
                user.password = tokens.get(1);
                user.role = tokens.get(2);
            }
            if (!user.userId.isEmpty() && DataCodec.isValidRole(user.role)) {
                data.users.put(user.userId, user);
            } else {
                data.unreadUsers.add(tokens);
            }
        }
        for (List<String> tokens : rec.orders) {
            if (tokens.size() < 5 || tokens.get(0).isEmpty()) {
                data.unreadOrders.add(tokens);
                continue;
            }
            Order order = new Order();
            order.fromDetails = tokens.get(1);
            order.toDetails = tokens.get(2);
            order.status = tokens.get(3);
            order.customerId = tokens.get(4);
            if (tokens.size() >= 8) {
                try {
                    order.weightKg = Fmt.stod(tokens.get(5));
                } catch (RuntimeException e) {
                    order.weightKg = 0.0;
                }
                try {
                    order.deliveryCharge = Fmt.stod(tokens.get(6));
                } catch (RuntimeException e) {
                    order.deliveryCharge = order.weightKg * data.chargePerKg; // calculateCharge
                }
                order.assignedDeliverymanId = tokens.get(7);
            }
            if (tokens.size() >= 12) {
                order.paymentMethod = tokens.get(8);
                order.paymentStatus = tokens.get(9);
                order.transactionId = tokens.get(10);
                order.paymentMobile = phone(tokens.get(11), data);
            }
            if (tokens.size() >= 18) {
                order.senderName = tokens.get(12);
                order.senderPhone = phone(tokens.get(13), data);
                order.senderAddress = tokens.get(14);
                order.receiverName = tokens.get(15);
                order.receiverPhone = phone(tokens.get(16), data);
                order.receiverAddress = tokens.get(17);
            }
            data.orders.put(tokens.get(0), order);
        }
    }

    private static String phone(String stored, DeliveryData data) {
        data.upgradeNeeded |= PhoneText.isOutdated(stored);
        return PhoneText.repairMobile(PhoneText.unwrap(stored));
    }

    /** A stored setting that is missing a sensible value falls back to the default. */
    private static double setting(String text, double upper, double fallback) {
        try {
            double v = Double.parseDouble(text.trim());
            return v > 0 && v <= upper ? v : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** The C++ code reads raw bytes; malformed UTF-8 is replaced rather than aborting the load. */
    private static String decodeUtf8(byte[] bytes) throws IOException {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPLACE)
                    .onUnmappableCharacter(CodingErrorAction.REPLACE)
                    .decode(java.nio.ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            throw new IOException(e);
        }
    }
}

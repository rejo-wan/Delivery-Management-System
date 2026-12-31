package com.deliveryapp;

import static org.junit.jupiter.api.Assertions.*;

import com.deliveryapp.backend.DeliveryBackend;
import com.deliveryapp.backend.Results.Placed;
import com.deliveryapp.model.Contact;
import com.deliveryapp.model.Order;
import com.deliveryapp.model.OrderEntry;
import com.deliveryapp.model.User;
import com.deliveryapp.persistence.CsvCodec;
import com.deliveryapp.persistence.DataCodec;
import com.deliveryapp.persistence.DataStore;
import com.deliveryapp.persistence.DeliveryData;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Persistence tests only ever use temporary fixtures; the user's real data folder is never touched. */
class PersistenceTest {
    @TempDir
    Path dir;

    private static final String BOM = "﻿";

    private Path users() {
        return dir.resolve("users.csv");
    }

    private Path orders() {
        return dir.resolve("orders.csv");
    }

    private Path settings() {
        return dir.resolve("settings.csv");
    }

    /** Writes the three CSV files (content without BOM) and loads them. */
    private DeliveryData load(String settingsCsv, String usersCsv, String ordersCsv) throws IOException {
        Files.writeString(settings(), settingsCsv, StandardCharsets.UTF_8);
        Files.writeString(users(), usersCsv, StandardCharsets.UTF_8);
        Files.writeString(orders(), ordersCsv, StandardCharsets.UTF_8);
        DeliveryData d = new DeliveryData();
        new DataStore(dir, "\n").load(d);
        return d;
    }

    private static final String USER_HDR = "user_id,name,password,role,mobile,email,address,nid\n";
    private static final String ORDER_HDR = "tracking_id,from,to,status,customer_id,weight_kg,delivery_charge,"
            + "deliveryman_id,payment_method,payment_status,transaction_id,payment_mobile\n";
    private static final String NEW_ORDER_HDR = ORDER_HDR.strip()
            + ",sender_name,sender_phone,sender_address,receiver_name,receiver_phone,receiver_address\n";
    private static final String SETTINGS_HDR = "key,value\n";

    @Test
    void firstRunCreatesEmptyCsvFiles() throws IOException {
        DeliveryData d = new DeliveryData();
        DataStore.LoadOutcome o = new DataStore(dir, "\n").load(d);
        assertEquals(DataStore.LoadOutcome.CREATED_NEW_FILE, o);
        assertEquals(BOM + "key,value\ncharge_per_kg,50\nmax_weight_kg,30\n", Files.readString(settings()));
        assertEquals(BOM + USER_HDR, Files.readString(users()));
        assertEquals(BOM + NEW_ORDER_HDR, Files.readString(orders()));
    }

    @Test
    void usersAreWrittenAsCsvRowsInOrderedKeyOrder() throws IOException {
        DeliveryBackend b = TestSupport.backend(dir);
        b.createUser(TestSupport.user("customer", "zed", "pw"));
        b.createUser(TestSupport.user("admin", "amy", "pw"));
        List<List<String>> rows = CsvCodec.parse(Files.readString(users()));
        assertEquals(List.of("amy", "zed"), List.of(rows.get(1).get(0), rows.get(2).get(0)));
        assertEquals("=\"01700000000\"", rows.get(2).get(4));
        assertTrue(rows.get(2).get(2).startsWith("pbkdf2-sha512$"), "password is stored hashed");
        assertFalse(rows.get(2).contains("pw"));
    }

    @Test
    void orderRecordHasTwelveFieldsAndRoundTrips() throws IOException {
        DeliveryBackend b = new DeliveryBackend(new DataStore(dir, "\n"), new Random(3));
        b.loadData();
        Placed p = TestSupport.place(b, "c1", 2.5);
        b.setPaymentMethod(p.trackingId(), "c1", "COD", "", "");
        String[] lines = Files.readString(orders()).split("\n");
        String orderLine = lines[lines.length - 1];
        assertTrue(orderLine.startsWith(p.trackingId() + ",\"Rajowan Biswas, 01711196925, House 12, Road 5, Dhaka\""),
                orderLine);
        List<String> fields = CsvCodec.parse(orderLine).get(0);
        assertEquals(18, fields.size());
        assertEquals(List.of("Placed", "c1", "2.5", "125", "", "COD", "Pending", "", ""), fields.subList(3, 12));
        assertEquals("=\"01711196925\"", fields.get(13));
        assertEquals("=\"01812345678\"", fields.get(16));
    }

    @Test
    void commasQuotesAndLineBreaksSurviveTheRoundTrip() throws IOException {
        DeliveryBackend b = TestSupport.backend(dir);
        b.createUser(TestSupport.user("customer", "c1", "pw"));
        Placed p = b.placeOrder("c1",
                new Contact("Rajowan Biswas", "01711196925", "House 5, Road \"7\",\r\nDhaka"),
                TestSupport.RECEIVER, 1);
        assertTrue(p.ok(), p.message());
        DeliveryBackend again = TestSupport.backend(dir);
        OrderEntry e = again.searchAllOrders(p.trackingId()).orElseThrow();
        assertEquals("House 5, Road \"7\", Dhaka", e.order().senderAddress);
        assertEquals("01711196925", e.order().senderPhone);
        assertEquals("01812345678", e.order().receiverPhone);
        assertEquals("Karim Ahmed, 01812345678, Mirpur 10, Dhaka", e.order().toDetails);
    }

    @Test
    void windowsLineEndingsAreAccepted() throws IOException {
        DeliveryData d = load("key,value\r\ncharge_per_kg,75.5\r\n",
                "user_id,name,password,role,mobile,email,address,nid\r\nu1,Una,pw,customer,017,u@e.com,Addr,\r\n",
                ORDER_HDR.replace("\n", "\r\n") + "A1234,f,t,Placed,u1,2,151,,,,,\r\n");
        assertEquals(75.5, d.chargePerKg);
        assertEquals("customer", d.users.get("u1").role);
        assertEquals("", d.users.get("u1").nid, "empty trailing field survives CRLF");
        assertEquals(151.0, d.orders.get("A1234").deliveryCharge);
    }

    @Test
    void writingUsesTheRequestedLineSeparator() throws IOException {
        DeliveryData d = new DeliveryData();
        new DataStore(dir, "\r\n").save(d);
        assertEquals(BOM + "key,value\r\ncharge_per_kg,50\r\nmax_weight_kg,30\r\n",
                Files.readString(settings()));
        DeliveryData reloaded = new DeliveryData();
        new DataStore(dir, "\r\n").load(reloaded);
        assertEquals(50.0, reloaded.chargePerKg);
    }

    @Test
    void filesStartWithAByteOrderMarkAndReadBackWithOrWithoutIt() throws IOException {
        new DataStore(dir, "\n").save(new DeliveryData());
        byte[] raw = Files.readAllBytes(users());
        assertEquals((byte) 0xEF, raw[0]);
        assertEquals((byte) 0xBB, raw[1]);
        assertEquals((byte) 0xBF, raw[2]);
        // a hand-edited file without BOM and without header row still loads
        DeliveryData d = load("charge_per_kg,80\n", "u1,Una,pw,customer,017,u@e.com,Addr,\n", "");
        assertEquals(80.0, d.chargePerKg);
        assertTrue(d.users.containsKey("u1"));
    }

    @Test
    void legacyThreeFieldUsersLoadWithIdAsName() throws IOException {
        DeliveryData d = load("", USER_HDR + "old,secret,customer\nold2,pw,deliveryman,x,y\n", "");
        User u = d.users.get("old");
        assertEquals("old", u.name);
        assertEquals("secret", u.password);
        assertEquals("customer", u.role);
        assertEquals("", u.mobile);
        assertEquals("old2", d.users.get("old2").name, "3..7 field rows use the legacy branch");
    }

    @Test
    void legacyOrderRecords() throws IOException {
        DeliveryData d = load(SETTINGS_HDR + "charge_per_kg,60\n", "",
                ORDER_HDR
                + "A1111,f,t,Placed,c1\n"                              // 5 fields: no weight/charge/assignee
                + "B2222,f,t,Approved,c1,2,bad,dm1\n"                   // 8 fields: bad charge -> weight*rate
                + "C3333,f,t,Delivered,c1,x,90,dm1,COD,Pending,T,017\n"); // bad weight -> 0
        Order a = d.orders.get("A1111");
        assertEquals(0.0, a.weightKg);
        assertEquals(0.0, a.deliveryCharge);
        assertEquals("", a.assignedDeliverymanId);
        Order b = d.orders.get("B2222");
        assertEquals(120.0, b.deliveryCharge);
        assertEquals("dm1", b.assignedDeliverymanId);
        assertEquals("", b.paymentMethod, "fewer than 12 fields leaves payment blank");
        Order c = d.orders.get("C3333");
        assertEquals(0.0, c.weightKg);
        assertEquals(90.0, c.deliveryCharge);
        assertEquals("COD", c.paymentMethod);
        assertEquals("017", c.paymentMobile);
    }

    @Test
    void csvCodecHandlesQuotingAndBlankLines() {
        assertEquals("a,\"b,c\",\"d\"\"e\",,\" f\"", CsvCodec.row(List.of("a", "b,c", "d\"e", "", " f")));
        List<List<String>> rows = CsvCodec.parse("a,b,,\n\n\"x\ny\",\"q\"\"\",z\r\n,\n");
        assertEquals(List.of(List.of("a", "b", "", ""), List.of("x\ny", "q\"", "z"), List.of("", "")), rows);
        assertEquals(List.of(), CsvCodec.parse(""));
        assertEquals(List.of(List.of("")), CsvCodec.parse("\"\"\n"));
    }

    @Test
    void emptyTrailingFieldsAreKeptByTheLegacySplitter() {
        List<String> t = DataCodec.splitLine("a|b||");
        assertEquals(List.of("a", "b", "", ""), t);
        assertEquals(List.of("", ""), DataCodec.splitLine("|"));
        assertEquals(List.of(), DataCodec.splitLine(""));
        assertEquals(List.of("a"), DataCodec.splitLine("a"));
    }

    @Test
    void invalidSettingsFallBackToDefaultsAndUnknownRowsAreKept() throws IOException {
        for (String bad : new String[] {"abc", "-5", "0", "NaN", "Infinity", ""}) {
            DeliveryData d = load(SETTINGS_HDR + "charge_per_kg," + bad + "\nmax_weight_kg," + bad + "\nother,1\n",
                    USER_HDR + "\nbadrow\n", "");
            assertEquals(50.0, d.chargePerKg, bad);
            assertEquals(30.0, d.maxWeightKg, bad);
            assertTrue(d.users.isEmpty());
            new DataStore(dir, "\n").save(d);
            assertTrue(Files.readString(settings()).contains("other,1"));
            assertTrue(Files.readString(users()).contains("badrow"));
        }
    }

    @Test
    void userWithEmptyIdIsSkipped() throws IOException {
        DeliveryData d = load("", USER_HDR + ",nobody,pw,customer,,,,\n", "");
        assertTrue(d.users.isEmpty(), "empty user id is skipped");
    }

    @Test
    void unusableRowsNeverCauseRecordsToBeDeleted() throws IOException {
        Files.writeString(settings(), SETTINGS_HDR + "charge_per_kg,99\n");
        Files.writeString(users(), USER_HDR + "u1,Una,pw,wizard,1,2,3,4\nok,Good,pw,customer,,,,\nold,secret,notarole\n");
        Files.writeString(orders(), ORDER_HDR + "A1000,f,t,Placed,ok,1,50,,,,,\nshort,row\n");
        DeliveryData d = new DeliveryData();
        DataStore store = new DataStore(dir, "\n");
        assertEquals(DataStore.LoadOutcome.LOADED, store.load(d));
        assertEquals(99.0, d.chargePerKg);
        assertEquals(Set.of("ok"), d.users.keySet());
        assertTrue(store.save(d));
        String savedUsers = Files.readString(users());
        assertTrue(savedUsers.contains("u1,Una,pw,wizard,1,2,3,4") && savedUsers.contains("old,secret,notarole"));
        assertTrue(Files.readString(orders()).contains("short,row"));
    }

    @Test
    void unreadableDataIsNeverOverwritten() throws IOException {
        String broken = USER_HDR + "u1,\"unterminated,pw,customer,,,,\nu2,B,pw,customer,,,,\n";
        Files.writeString(users(), broken);
        DeliveryData d = new DeliveryData();
        DataStore store = new DataStore(dir, "\n");
        assertEquals(DataStore.LoadOutcome.READ_FAILED, store.load(d));
        assertFalse(store.save(d), "saving is refused");
        assertEquals(broken, Files.readString(users()));
    }

    @Test
    void duplicateUserRowsLastOneWins() throws IOException {
        DeliveryData d = load("", USER_HDR + "u,A,pw1,customer,,,,\nu,B,pw2,customer,,,,\n", "");
        assertEquals("B", d.users.get("u").name);
    }

    @Test
    void missingSingleFileIsTreatedAsEmptySection() throws IOException {
        new DataStore(dir, "\n").save(new DeliveryData());
        Files.delete(orders());
        DeliveryData d = new DeliveryData();
        assertEquals(DataStore.LoadOutcome.LOADED, new DataStore(dir, "\n").load(d));
        assertTrue(d.orders.isEmpty());
    }

    @Test
    void oldPipeSeparatedFileIsImportedOnceAndLeftUntouched() throws IOException {
        String legacy = "SETTINGS\ncharge_per_kg|75\nUSERS\nu1|Una|pw|customer|017|u@e.com|Addr|\n"
                + "ORDERS\nA1000|f|t|Placed|u1|2|150|||||\nDELIVERY_ORDERS\nB2000|f|t|Placed|u1|1|50|||||\n";
        Files.writeString(dir.resolve("delivery_data.txt"), legacy);
        DeliveryData d = new DeliveryData();
        assertEquals(DataStore.LoadOutcome.IMPORTED_FROM_TEXT, new DataStore(dir, "\n").load(d));
        assertEquals(75.0, d.chargePerKg);
        assertEquals("Una", d.users.get("u1").name);
        assertEquals(150.0, d.orders.get("A1000").deliveryCharge);
        assertFalse(d.orders.containsKey("B2000"), "obsolete section ignored");
        assertEquals(legacy, Files.readString(dir.resolve("delivery_data.txt")));
        assertTrue(Files.readString(orders()).contains("A1000,f,t,Placed,u1,2,150,,,,,,"));
        // second start uses the CSV files and never re-imports
        DeliveryData again = new DeliveryData();
        assertEquals(DataStore.LoadOutcome.LOADED, new DataStore(dir, "\n").load(again));
        assertEquals(75.0, again.chargePerKg);
    }

    @Test
    void oldTextFileWithAnUnknownRoleKeepsTheRow() throws IOException {
        Files.writeString(dir.resolve("delivery_data.txt"), "USERS\nu1|Una|pw|wizard|1|2|3|4\n");
        DeliveryData d = new DeliveryData();
        assertEquals(DataStore.LoadOutcome.IMPORTED_FROM_TEXT, new DataStore(dir, "\n").load(d));
        assertTrue(d.users.isEmpty());
        assertTrue(Files.readString(users()).contains("wizard"));
        assertTrue(Files.exists(dir.resolve("delivery_data.txt")));
    }

    @Test
    void utf8RoundTrip() throws IOException {
        DeliveryBackend b = TestSupport.backend(dir);
        User u = TestSupport.user("customer", "rahim", "pw");
        u.userId = "rahim";
        u.email = "rahim@example.com";
        u.name = "রহিম উদ্দিন";
        u.address = "গ্রাম: সোনাপুর, জেলা: যশোর";
        assertTrue(b.createUser(u).ok());
        DeliveryBackend again = TestSupport.backend(dir);
        assertEquals(u.name, again.getUser(u.userId).orElseThrow().name);
    }

    @Test
    void defaultLocationIsUnderUserHomeUnlessOverridden() {
        String old = System.getProperty(DataStore.DIR_PROPERTY);
        try {
            System.clearProperty(DataStore.DIR_PROPERTY);
            Path p = DataStore.defaultDir();
            assertEquals("DeliveryManagementSystem", p.getFileName().toString());
            assertEquals(Path.of(System.getProperty("user.home")), p.getParent());
            System.setProperty(DataStore.DIR_PROPERTY, dir.toString());
            assertEquals(dir, DataStore.defaultDir());
        } finally {
            if (old == null) {
                System.clearProperty(DataStore.DIR_PROPERTY);
            } else {
                System.setProperty(DataStore.DIR_PROPERTY, old);
            }
        }
    }
}

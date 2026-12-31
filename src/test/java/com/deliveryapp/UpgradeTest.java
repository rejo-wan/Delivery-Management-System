package com.deliveryapp;

import static org.junit.jupiter.api.Assertions.*;

import com.deliveryapp.backend.DeliveryBackend;
import com.deliveryapp.model.Order;
import com.deliveryapp.persistence.CsvCodec;
import com.deliveryapp.persistence.PhoneText;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Opening data written by the previous version: nothing is lost, logins keep working. */
class UpgradeTest {
    @TempDir
    Path dir;

    private void writeOldData() throws IOException {
        Files.writeString(dir.resolve("settings.csv"), "key,value\ncharge_per_kg,75\n");
        Files.writeString(dir.resolve("users.csv"), "user_id,name,password,role,mobile,email,address,nid\n"
                + "old_user@1,***,\"my,pass\",customer,1711196925,bad-email,,\n"
                + "dm1,Dm,abc,deliveryman,01812345678,d@x.com,Dhaka,12345\n"
                + "legacy,secret,admin\n"
                + "c3,C,pw,customer,12345,c@x.com,Dhaka,\n");
        Files.writeString(dir.resolve("orders.csv"), "tracking_id,from,to,status,customer_id,weight_kg,"
                + "delivery_charge,deliveryman_id,payment_method,payment_status,transaction_id,payment_mobile\n"
                + "A1000,Sender 1711196925,t,Delivered,old_user@1,500,37500,dm1,bKash,Payment Done,1712345678,1911196925\n");
    }

    @Test
    void existingUsersStillLogInAndPasswordsBecomeHashes() throws IOException {
        writeOldData();
        DeliveryBackend b = TestSupport.backend(dir);
        assertTrue(b.login("old_user@1", "my,pass", "customer"));
        assertTrue(b.login("dm1", "abc", "deliveryman"));
        assertTrue(b.login("legacy", "secret", "admin"));
        assertFalse(b.login("dm1", "abd", "deliveryman"));
        List<List<String>> users = CsvCodec.parse(Files.readString(dir.resolve("users.csv")));
        assertEquals(5, users.size());
        assertTrue(users.stream().skip(1).allMatch(r -> r.get(2).startsWith("pbkdf2-sha512$")));
        // a second start keeps the same hashes and logins
        String once = Files.readString(dir.resolve("users.csv"));
        assertTrue(TestSupport.backend(dir).login("dm1", "abc", "deliveryman"));
        assertEquals(once, Files.readString(dir.resolve("users.csv")));
    }

    @Test
    void lostLeadingZerosAreRestoredAndOtherNumbersLeftAlone() throws IOException {
        writeOldData();
        DeliveryBackend b = TestSupport.backend(dir);
        assertEquals("01711196925", b.getUser("old_user@1").orElseThrow().mobile);
        assertEquals("01812345678", b.getUser("dm1").orElseThrow().mobile);
        assertEquals("12345", b.getUser("c3").orElseThrow().mobile);
        assertEquals("12345", b.getUser("dm1").orElseThrow().nid, "old NID is kept, not rejected");
        Order o = b.searchAllOrders("A1000").orElseThrow().order();
        assertEquals("01911196925", o.paymentMobile);
        assertEquals("1712345678", o.transactionId);
        assertEquals("Sender 1711196925", o.fromDetails, "free text is not edited");
        assertEquals(500.0, o.weightKg, "old orders above the new limit are kept");
        assertEquals(37500.0, o.deliveryCharge);
        assertEquals(75.0, b.getChargePerKg());
        assertTrue(Files.readString(dir.resolve("users.csv")).contains("\"=\"\"01711196925\"\"\""));
    }

    @Test
    void aBackupWithoutReadablePasswordsIsMadeFirst() throws IOException {
        writeOldData();
        TestSupport.backend(dir);
        Path backup;
        try (Stream<Path> s = Files.list(dir.resolve("backup-before-upgrade"))) {
            List<Path> folders = s.toList();
            assertEquals(1, folders.size());
            backup = folders.get(0);
        }
        String users = Files.readString(backup.resolve("users.csv"));
        assertTrue(users.contains("1711196925"), "original values are preserved");
        assertFalse(users.contains("my,pass") || users.contains(",abc,") || users.contains("secret"));
        assertTrue(Files.readString(backup.resolve("orders.csv")).contains("A1000"));
    }

    @Test
    void phoneTextRules() {
        assertEquals("01711196925", PhoneText.repairMobile("1711196925"));
        for (String keep : new String[] {"01711196925", "1211196925", "171119692", "17111969255", "abc", ""}) {
            assertEquals(keep, PhoneText.repairMobile(keep));
        }
        assertEquals("=\"01711196925\"", PhoneText.protect("01711196925"));
        assertEquals("01711196925", PhoneText.unwrap("=\"01711196925\""));
        assertEquals("", PhoneText.protect(""));
        assertEquals("=SUM(A1)", PhoneText.unwrap("=SUM(A1)"));
    }

    @Test
    void aFailedSaveIsReportedAndUndone() throws IOException {
        DeliveryBackend b = TestSupport.backend(dir);
        b.createUser(TestSupport.user("customer", "c1", "oldpw"));
        // a directory where the temporary file belongs makes writing fail
        Files.createDirectory(dir.resolve("users.csv.tmp"));
        Files.writeString(dir.resolve("users.csv.tmp").resolve("x"), "x");
        assertFalse(b.changePassword("c1", "oldpw", "newpass1").ok());
        assertTrue(b.login("c1", "oldpw", "customer"));
        assertFalse(b.createUser(TestSupport.user("customer", "c2", "pw")).ok());
        assertTrue(b.getUser("c2").isEmpty());
    }
}

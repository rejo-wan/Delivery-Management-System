package com.deliveryapp.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Copy of the data files taken just before records from an older version are rewritten. Every value is kept
 * as it was, except that plain-text passwords are replaced by their hashes so no readable copy remains.
 */
public final class UpgradeBackup {
    private UpgradeBackup() {
    }

    public static boolean create(DataStore store, Map<String, String> hashedPasswordsById) {
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"));
        Path folder = store.directory().resolve("backup-before-upgrade").resolve(stamp);
        try {
            Files.createDirectories(folder);
            for (Path source : new Path[] {store.settingsFile(), store.ordersFile()}) {
                if (Files.exists(source)) {
                    Files.copy(source, folder.resolve(source.getFileName()));
                }
            }
            if (!Files.exists(store.usersFile())) {
                return true;
            }
            String text = new String(Files.readAllBytes(store.usersFile()), StandardCharsets.UTF_8);
            List<List<String>> rows = new ArrayList<>();
            for (List<String> row : CsvCodec.parse(text)) {
                List<String> copy = new ArrayList<>(row);
                String hash = row.isEmpty() ? null : hashedPasswordsById.get(row.get(0));
                int column = copy.size() >= 8 ? 2 : 1; // legacy short records: id,password,role
                if (hash != null && copy.size() > column) {
                    copy.set(column, hash);
                }
                rows.add(copy);
            }
            return store.write(folder.resolve(DataStore.USERS_FILE), rows);
        } catch (IOException e) {
            return false;
        }
    }
}

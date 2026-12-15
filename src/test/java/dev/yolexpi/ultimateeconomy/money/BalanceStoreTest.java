package dev.yolexpi.ultimateeconomy.money;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BalanceStoreTest {
    @TempDir
    Path tempDir;

    private static Logger quietLogger() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        return logger;
    }

    private MoneyService service() {
        return new MoneyService(new BalanceStore(tempDir, quietLogger()), quietLogger());
    }

    private String readFile(String name) throws Exception {
        return Files.readString(tempDir.resolve(name), StandardCharsets.UTF_8);
    }

    @Test
    void everySaveWritesBackupAndLeavesNoTemporaryFiles() throws Exception {
        UUID playerId = UUID.randomUUID();
        service().addBalance(playerId, 250);

        Path main = tempDir.resolve(BalanceStore.FILE_NAME);
        Path backup = tempDir.resolve(BalanceStore.BACKUP_FILE_NAME);
        assertTrue(Files.exists(main));
        assertTrue(Files.exists(backup));
        assertEquals(readFile(BalanceStore.FILE_NAME), readFile(BalanceStore.BACKUP_FILE_NAME));
        try (Stream<Path> files = Files.list(tempDir)) {
            assertTrue(files.noneMatch(path -> path.getFileName().toString().endsWith(".tmp")));
        }
    }

    @Test
    void damagedMainFileIsRestoredFromBackup() throws Exception {
        UUID playerId = UUID.randomUUID();
        MoneyService service = service();
        service.rememberName(playerId, "Alex");
        service.addBalance(playerId, 250);
        Files.writeString(tempDir.resolve(BalanceStore.FILE_NAME), "balances: [broken\n", StandardCharsets.UTF_8);

        MoneyService reloaded = service();

        assertEquals(250, reloaded.getBalance(playerId));
        assertTrue(readFile(BalanceStore.FILE_NAME).contains(playerId + ": 250"));
        assertTrue(Files.exists(tempDir.resolve(BalanceStore.CORRUPT_FILE_NAME)));
        assertEquals(250, service().getBalance(playerId));
    }

    @Test
    void missingMainFileIsRestoredFromBackup() throws Exception {
        UUID playerId = UUID.randomUUID();
        service().addBalance(playerId, 900);
        Files.delete(tempDir.resolve(BalanceStore.FILE_NAME));

        MoneyService reloaded = service();

        assertEquals(900, reloaded.getBalance(playerId));
        assertTrue(Files.exists(tempDir.resolve(BalanceStore.FILE_NAME)));
    }

    @Test
    void damagedMainWithoutBackupIsKeptAndReplaced() throws Exception {
        Path main = tempDir.resolve(BalanceStore.FILE_NAME);
        Files.writeString(main, "this is not a balances file\n", StandardCharsets.UTF_8);

        MoneyService service = service();

        assertEquals(0, service.getBalance(UUID.randomUUID()));
        Path corrupt = tempDir.resolve(BalanceStore.CORRUPT_FILE_NAME);
        assertTrue(Files.exists(corrupt));
        assertEquals("this is not a balances file\n",
                Files.readString(corrupt, StandardCharsets.UTF_8));
        assertTrue(readFile(BalanceStore.FILE_NAME).contains("balances: {}"));
        assertTrue(readFile(BalanceStore.FILE_NAME).contains("aliases: {}"));
    }

    @Test
    void wrongTypeInBalancesSectionFallsBackToBackup() throws Exception {
        UUID playerId = UUID.randomUUID();
        MoneyService service = service();
        service.addBalance(playerId, 100);
        Files.writeString(tempDir.resolve(BalanceStore.FILE_NAME), "balances: 123\n", StandardCharsets.UTF_8);

        MoneyService reloaded = service();

        assertEquals(100, reloaded.getBalance(playerId));
    }

    @Test
    void loadedAliasesAreSavedAndSkippedWhenInvalid() throws Exception {
        UUID account = UUID.randomUUID();
        UUID alias = UUID.randomUUID();
        Files.writeString(tempDir.resolve(BalanceStore.FILE_NAME), """
                balances:
                  "%s": 50
                names:
                  "%s": "Linked"
                aliases:
                  "%s": "%s"
                  "%s": "%s"
                """.formatted(account, account, alias, account, account, account), StandardCharsets.UTF_8);

        MoneyService service = service();
        service.addBalance(alias, 1);

        assertEquals(51, service.getBalance(alias));
        assertEquals(51, service.getBalance(account));
        String saved = readFile(BalanceStore.FILE_NAME);
        assertTrue(saved.contains(alias + ": " + account), saved);
        assertFalse(saved.contains(account + ": " + account), saved);
    }
}

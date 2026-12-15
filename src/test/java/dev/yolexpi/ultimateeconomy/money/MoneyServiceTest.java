package dev.yolexpi.ultimateeconomy.money;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MoneyServiceTest {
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

    @Test
    void createsBalanceFileAndStartsAtZero() throws Exception {
        MoneyService service = service();

        Path file = tempDir.resolve(BalanceStore.FILE_NAME);
        assertTrue(Files.exists(file));
        String content = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(content.contains("Ultimate Economy player balances."));
        assertTrue(content.contains("aliases: {}"), content);
        assertEquals(0, service.getBalance(UUID.randomUUID()));
    }

    @Test
    void emptyBalanceFileReloadsWithoutRecovery() {
        service();

        MoneyService reloaded = service();

        assertEquals(0, reloaded.getBalance(UUID.randomUUID()));
        assertFalse(Files.exists(tempDir.resolve(BalanceStore.CORRUPT_FILE_NAME)));
    }

    @Test
    void addBalancePersistsAcrossReload() {
        UUID playerId = UUID.randomUUID();
        MoneyService service = service();

        assertEquals(250, service.addBalance(playerId, 250));
        assertEquals(1_000, service.addBalance(playerId, 750));
        assertEquals(1_000, service.addBalance(playerId, 0));
        assertEquals(1_000, service.addBalance(playerId, -50));

        MoneyService reloaded = service();
        assertEquals(1_000, reloaded.getBalance(playerId));
    }

    @Test
    void addBalanceStopsAtLongMaxValue() {
        UUID playerId = UUID.randomUUID();
        MoneyService service = service();
        service.setBalance(playerId, Long.MAX_VALUE - 10);

        assertEquals(Long.MAX_VALUE, service.addBalance(playerId, 100));
        assertEquals(Long.MAX_VALUE, service.getBalance(playerId));
    }

    @Test
    void setBalanceRejectsNegativeValues() {
        MoneyService service = service();
        assertThrows(IllegalArgumentException.class, () -> service.setBalance(UUID.randomUUID(), -1));
    }

    @Test
    void remembersNamesForOfflineLookups() {
        UUID playerId = UUID.randomUUID();
        MoneyService service = service();
        service.rememberName(playerId, "Steve");
        service.setBalance(playerId, 1234);

        assertEquals(Optional.of(playerId), service.findUuidByName("steve"));
        assertEquals(Optional.of("Steve"), service.getName(playerId));

        MoneyService reloaded = service();
        assertEquals(Optional.of(playerId), reloaded.findUuidByName("STEVE"));
        assertEquals(1234, reloaded.getBalance(playerId));
    }

    @Test
    void changingNameRemovesOldNameLookup() {
        UUID playerId = UUID.randomUUID();
        MoneyService service = service();
        service.rememberName(playerId, "OldName");
        service.rememberName(playerId, "NewName");

        assertTrue(service.findUuidByName("OldName").isEmpty());
        assertEquals(Optional.of(playerId), service.findUuidByName("newname"));
        assertEquals(Optional.of("NewName"), service.getName(playerId));
    }

    @Test
    void onlineRenameDoesNotGiveOldBalanceToNewOwner() {
        UUID oldOwner = UUID.randomUUID();
        UUID newOwner = UUID.randomUUID();
        MoneyService service = service();
        service.rememberName(oldOwner, "Steve");
        service.addBalance(oldOwner, 500);
        service.rememberName(oldOwner, "Alex");

        service.rememberName(newOwner, "Steve");

        assertEquals(500, service.getBalance(oldOwner));
        assertEquals(0, service.getBalance(newOwner));
        assertEquals(Optional.of(oldOwner), service.findUuidByName("alex"));
        assertEquals(Optional.of(newOwner), service.findUuidByName("steve"));
    }

    @Test
    void linksOnlineAndOfflineUuidsOfTheSamePlayer() throws Exception {
        UUID onlineId = UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5");
        UUID offlineId = MoneyService.offlineUuid("Notch");
        MoneyService service = service();
        service.rememberName(offlineId, "Notch");
        service.addBalance(offlineId, 500);

        service.rememberName(onlineId, "Notch");

        assertEquals(500, service.getBalance(onlineId));
        assertEquals(500, service.getBalance(offlineId));
        assertEquals(Optional.of("Notch"), service.getName(onlineId));
        assertTrue(Files.readString(tempDir.resolve(BalanceStore.FILE_NAME), StandardCharsets.UTF_8)
                .contains(onlineId + ": " + offlineId));

        MoneyService reloaded = service();
        assertEquals(500, reloaded.getBalance(onlineId));
        assertEquals(500, reloaded.getBalance(offlineId));
        assertEquals(Optional.of(offlineId), reloaded.findUuidByName("notch"));
    }

    @Test
    void linksOfflineJoinsToExistingOnlineAccountAndIgnoresNameCase() {
        UUID onlineId = UUID.randomUUID();
        UUID offlineId = MoneyService.offlineUuid("Alex");
        UUID lowerOfflineId = MoneyService.offlineUuid("alex");
        MoneyService service = service();
        service.rememberName(onlineId, "Alex");
        service.addBalance(onlineId, 700);

        service.rememberName(offlineId, "Alex");
        service.rememberName(lowerOfflineId, "alex");

        assertEquals(700, service.getBalance(onlineId));
        assertEquals(700, service.getBalance(offlineId));
        assertEquals(700, service.getBalance(lowerOfflineId));
        assertEquals(Optional.of(onlineId), service.findUuidByName("ALEX"));

        MoneyService reloaded = service();
        assertEquals(700, reloaded.getBalance(offlineId));
        assertEquals(700, reloaded.getBalance(lowerOfflineId));
        assertEquals(Optional.of(onlineId), reloaded.findUuidByName("alex"));
        assertEquals(Optional.of("alex"), reloaded.getName(onlineId));
    }

    @Test
    void mergesSplitBalancesWhenBothUuidsAlreadyHaveMoney() {
        UUID onlineId = UUID.randomUUID();
        UUID offlineId = MoneyService.offlineUuid("Steve");
        MoneyService service = service();
        service.rememberName(offlineId, "Steve");
        service.addBalance(offlineId, 100);
        service.setBalance(onlineId, 250);

        service.rememberName(onlineId, "Steve");

        assertEquals(350, service.getBalance(onlineId));
        assertEquals(350, service.getBalance(offlineId));
        assertEquals(Optional.of(onlineId), service.findUuidByName("steve"));

        MoneyService reloaded = service();
        assertEquals(350, reloaded.getBalance(onlineId));
        assertEquals(350, reloaded.getBalance(offlineId));
    }

    @Test
    void mergingBalancesStopsAtLongMaxValue() {
        UUID onlineId = UUID.randomUUID();
        UUID offlineId = MoneyService.offlineUuid("Steve");
        MoneyService service = service();
        service.rememberName(offlineId, "Steve");
        service.addBalance(offlineId, 100);
        service.setBalance(onlineId, Long.MAX_VALUE - 50);

        service.rememberName(onlineId, "Steve");

        assertEquals(Long.MAX_VALUE, service.getBalance(onlineId));
        assertEquals(Long.MAX_VALUE, service.getBalance(offlineId));
    }

    @Test
    void mergesDuplicateAccountsFromLegacyFile() throws Exception {
        UUID offlineId = MoneyService.offlineUuid("Dup");
        UUID onlineId = UUID.randomUUID();
        Files.writeString(tempDir.resolve(BalanceStore.FILE_NAME), """
                balances:
                  "%s": 100
                  "%s": 200
                names:
                  "%s": "Dup"
                  "%s": "Dup"
                """.formatted(offlineId, onlineId, offlineId, onlineId), StandardCharsets.UTF_8);

        MoneyService service = service();

        assertEquals(300, service.getBalance(offlineId));
        assertEquals(300, service.getBalance(onlineId));
        assertEquals(Optional.of(onlineId), service.findUuidByName("dup"));

        MoneyService reloaded = service();
        assertEquals(300, reloaded.getBalance(offlineId));
        assertEquals(300, reloaded.getBalance(onlineId));
    }

    @Test
    void movesBalanceStoredUnderAliasAndFlattensChains() throws Exception {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID account = UUID.randomUUID();
        Files.writeString(tempDir.resolve(BalanceStore.FILE_NAME), """
                balances:
                  "%s": 10
                  "%s": 20
                  "%s": 30
                names:
                  "%s": "Chain"
                aliases:
                  "%s": "%s"
                  "%s": "%s"
                """.formatted(first, second, account, account, first, second, second, account),
                StandardCharsets.UTF_8);

        MoneyService service = service();

        assertEquals(60, service.getBalance(first));
        assertEquals(60, service.getBalance(second));
        assertEquals(60, service.getBalance(account));
        assertEquals(Optional.of(account), service.findUuidByName("chain"));

        MoneyService reloaded = service();
        assertEquals(60, reloaded.getBalance(first));
        assertEquals(60, reloaded.getBalance(account));
    }

    @Test
    void dropsBrokenAliasAndKeepsItsOwnBalance() throws Exception {
        UUID aliasId = UUID.randomUUID();
        UUID missingTarget = UUID.randomUUID();
        Files.writeString(tempDir.resolve(BalanceStore.FILE_NAME), """
                balances:
                  "%s": 100
                aliases:
                  "%s": "%s"
                """.formatted(aliasId, aliasId, missingTarget), StandardCharsets.UTF_8);

        MoneyService service = service();

        assertEquals(100, service.getBalance(aliasId));
        MoneyService reloaded = service();
        assertEquals(100, reloaded.getBalance(aliasId));
    }

    @Test
    void invalidSavedValuesAreSkipped() throws Exception {
        UUID valid = UUID.randomUUID();
        Files.writeString(tempDir.resolve(BalanceStore.FILE_NAME), """
                balances:
                  "%s": 500
                  "not-a-uuid": 900
                names:
                  "%s": "Alex"
                aliases:
                  "also-not-a-uuid": "%s"
                  "%s": "%s"
                """.formatted(valid, valid, valid, valid, valid), StandardCharsets.UTF_8);

        MoneyService service = service();

        assertEquals(500, service.getBalance(valid));
        assertEquals(Optional.of(valid), service.findUuidByName("alex"));
    }
}

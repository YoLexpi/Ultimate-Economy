package dev.yolexpi.ultimateeconomy.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeatureStateStoreTest {
    @TempDir
    Path tempDir;

    private static Logger quietLogger(List<LogRecord> records) {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.setLevel(Level.ALL);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                records.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        return logger;
    }

    @Test
    void loadCreatesDefaultFile() throws Exception {
        FeatureStateStore store = new FeatureStateStore(tempDir, quietLogger(new ArrayList<>()));

        assertTrue(store.load().isEmpty());

        Path file = tempDir.resolve(FeatureStateStore.FILE_NAME);
        assertTrue(Files.exists(file));
        String content = Files.readString(file);
        assertTrue(content.contains("features: {}"), content);
        assertTrue(content.contains("Valid values: enabled, maintenance, disabled."), content);
    }

    @Test
    void savesAndLoadsAllStates() throws Exception {
        FeatureStateStore store = new FeatureStateStore(tempDir, quietLogger(new ArrayList<>()));
        Map<String, FeatureState> states = new LinkedHashMap<>();
        states.put("shop", FeatureState.ENABLED);
        states.put("auction-house", FeatureState.MAINTENANCE);
        states.put("bank", FeatureState.DISABLED);

        store.save(states);

        assertEquals(states, store.load());
    }

    @Test
    void warnsAndSkipsInvalidState() throws Exception {
        Path file = tempDir.resolve(FeatureStateStore.FILE_NAME);
        Files.createDirectories(tempDir);
        Files.writeString(file, """
                features:
                  shop: enabled
                  bank: something-else
                """);
        List<LogRecord> records = new ArrayList<>();
        FeatureStateStore store = new FeatureStateStore(tempDir, quietLogger(records));

        Map<String, FeatureState> states = store.load();

        assertEquals(Map.of("shop", FeatureState.ENABLED), states);
        assertEquals(1, records.size());
        assertEquals(Level.WARNING, records.get(0).getLevel());
        assertTrue(records.get(0).getMessage().contains("something-else"));
    }

    @Test
    void missingFeaturesSectionLoadsEmptyMap() throws Exception {
        Files.createDirectories(tempDir);
        Files.writeString(tempDir.resolve(FeatureStateStore.FILE_NAME), "other: value\n");
        FeatureStateStore store = new FeatureStateStore(tempDir, quietLogger(new ArrayList<>()));

        assertTrue(store.load().isEmpty());
    }
}

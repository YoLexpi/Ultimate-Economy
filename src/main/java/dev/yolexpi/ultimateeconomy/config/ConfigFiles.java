package dev.yolexpi.ultimateeconomy.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Copies bundled configuration files into the plugin data folder.
 */
public final class ConfigFiles {
    private ConfigFiles() {
    }

    /**
     * Creates the file from the bundled resource when it does not exist yet.
     * Existing files are never overwritten.
     */
    public static boolean ensureResource(Path dataFolder, String resourceName, Class<?> anchor, Logger logger) {
        Path target = dataFolder.resolve(resourceName);
        if (Files.exists(target)) {
            return true;
        }
        try {
            Path parent = target.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (InputStream input = anchor.getResourceAsStream("/" + resourceName)) {
                if (input == null) {
                    logger.severe("Bundled resource /" + resourceName + " is missing.");
                    return false;
                }
                Files.copy(input, target);
            }
            return true;
        } catch (IOException exception) {
            logger.log(Level.SEVERE, "Could not create " + target, exception);
            return false;
        }
    }
}

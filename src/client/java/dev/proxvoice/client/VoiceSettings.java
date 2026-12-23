package dev.proxvoice.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class VoiceSettings {
    private static final Logger LOGGER = LoggerFactory.getLogger("Proxvoice");
    private static final String FILE_NAME = "proxvoice.properties";

    private VoiceSettings() {}

    public static void load(Path gameDirectory) {
        Path file = gameDirectory.resolve("config").resolve(FILE_NAME);
        if (!Files.exists(file)) return;

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(file)) {
            properties.load(input);
        } catch (IOException e) {
            LOGGER.error("Could not load Proxvoice settings from {}", file, e);
            return;
        }

        Audio.openMic = readBoolean(properties, "openMic", Audio.openMic);
        Audio.muted = readBoolean(properties, "muted", Audio.muted);
        Audio.showIndicator = readBoolean(properties, "showIndicator", Audio.showIndicator);
        Audio.effect = readInt(properties, "effect", Audio.effect, 0, Audio.EFFECTS.length - 1, 1);
        Audio.pitchPercent = readInt(properties, "pitchPercent", Audio.pitchPercent, 50, 200, 25);
        Audio.micSensitivityPercent = readInt(properties, "micSensitivityPercent",
                Audio.micSensitivityPercent, 50, 200, 25);
        Audio.voiceVolumePercent = readInt(properties, "voiceVolumePercent",
                Audio.voiceVolumePercent, 0, 200, 25);
    }

    public static void save(Path gameDirectory) {
        Path file = gameDirectory.resolve("config").resolve(FILE_NAME);
        Properties properties = new Properties();
        properties.setProperty("openMic", Boolean.toString(Audio.openMic));
        properties.setProperty("muted", Boolean.toString(Audio.muted));
        properties.setProperty("showIndicator", Boolean.toString(Audio.showIndicator));
        properties.setProperty("effect", Integer.toString(Audio.effect));
        properties.setProperty("pitchPercent", Integer.toString(Audio.pitchPercent));
        properties.setProperty("micSensitivityPercent", Integer.toString(Audio.micSensitivityPercent));
        properties.setProperty("voiceVolumePercent", Integer.toString(Audio.voiceVolumePercent));

        try {
            Files.createDirectories(file.getParent());
            try (OutputStream output = Files.newOutputStream(file)) {
                properties.store(output, "Proxvoice settings");
            }
        } catch (IOException e) {
            LOGGER.error("Could not save Proxvoice settings to {}", file, e);
        }
    }

    private static boolean readBoolean(Properties properties, String key, boolean fallback) {
        String value = properties.getProperty(key);
        if (value == null) return fallback;
        if (value.equalsIgnoreCase("true")) return true;
        if (value.equalsIgnoreCase("false")) return false;
        LOGGER.warn("Ignoring invalid Proxvoice setting {}={}", key, value);
        return fallback;
    }

    private static int readInt(Properties properties, String key, int fallback, int min, int max, int step) {
        String value = properties.getProperty(key);
        if (value == null) return fallback;
        try {
            int parsed = Integer.parseInt(value);
            if (parsed >= min && parsed <= max && (parsed - min) % step == 0) return parsed;
        } catch (NumberFormatException ignored) {
            LOGGER.warn("Ignoring invalid Proxvoice setting {}={}", key, value);
            return fallback;
        }
        LOGGER.warn("Ignoring out-of-range Proxvoice setting {}={}", key, value);
        return fallback;
    }
}

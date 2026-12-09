import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

// config.ini handler
public class Config {

    public static Path path() {
        // test builds go to local config file
        String override = System.getProperty("automation.config");
        if (override != null) {
            return Path.of(override);
        }
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        String localAppData = System.getenv("LOCALAPPDATA");
        if (windows && localAppData != null && !localAppData.isBlank()) {
            return Path.of(localAppData, "AutomationAssistant", "config.ini");
        }
        return Path.of(System.getProperty("user.home"), ".config", "automation-assistant", "config.ini");
    }

    // Settings Applier-inator
    public static void load(NotifPopup popup, InputTracker tracker,
                            SequenceLearner learner, PatternDetector detector) {
        Path file = path();
        if (!Files.exists(file)) {
            return;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            p.load(in);
        } catch (IOException e) {
            System.out.println("[Config] couldn't read " + file + ": " + e.getMessage());
            return;
        }

        int timeout = readInt(p, "timeoutSeconds", popup.getTimeoutMs() / 1000);
        if (timeout > 0) {
            popup.setTimeoutMs(timeout * 1000);
        }

        // Only apply if valid
        int match = readInt(p, "minMatchLength", detector.getMinMatchLength());
        int min = readInt(p, "minSequenceLength", learner.getMinSequenceLength());
        int max = readInt(p, "maxSequenceLength", learner.getMaxSequenceLength());
        if (match > 0 && match <= min && min <= max && max <= InputTracker.MAX_RECORDED) {
            learner.setMaxSequenceLength(max);
            learner.setMinSequenceLength(min);
            detector.setMinMatchLength(match);
        }

        if (p.getProperty("recording") != null) {
            tracker.setRecording(Boolean.parseBoolean(p.getProperty("recording")));
        }
    }

    public static void save(NotifPopup popup, InputTracker tracker,
                            SequenceLearner learner, PatternDetector detector) throws IOException {
        Properties p = new Properties();
        p.setProperty("timeoutSeconds", String.valueOf(popup.getTimeoutMs() / 1000));
        p.setProperty("minMatchLength", String.valueOf(detector.getMinMatchLength()));
        p.setProperty("minSequenceLength", String.valueOf(learner.getMinSequenceLength()));
        p.setProperty("maxSequenceLength", String.valueOf(learner.getMaxSequenceLength()));
        p.setProperty("recording", String.valueOf(tracker.isRecording()));

        Path file = path();
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent); //so tests don't explode
        }
        try (OutputStream out = Files.newOutputStream(file)) {
            p.store(out, "Automation Assistant settings");
        }
    }

    private static int readInt(Properties p, String key, int fallback) {
        try {
            return Integer.parseInt(p.getProperty(key, "").trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
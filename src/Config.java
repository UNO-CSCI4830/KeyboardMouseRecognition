import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.function.Consumer;

// config.ini handler
public class Config {

    private static volatile HotKeyState hotkeyState;

    public static void setHotKeyState(HotKeyState hotkeyState) {
        Config.hotkeyState = hotkeyState;
    }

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

        HotKeyState state = hotkeyState;
        if (state != null) {
            applyHotkey(p, "hotkey_stop_replay", state::setStopReplay);
            applyHotkey(p, "hotkey_approve_popup", state::setApprovePopup);
            applyHotkey(p, "hotkey_dismiss_popup", state::setDismissPopup);
        }
    }

    private static void applyHotkey(Properties properties, String property,
                                    Consumer<String> setter) {
        String binding = properties.getProperty(property);
        if (binding == null || binding.isBlank()) {
            return;
        }
        try {
            setter.accept(binding.trim());
        } catch (IllegalArgumentException e) {
            // Leave the default/current binding intact rather than failing startup.
            System.out.println("[Config] ignoring invalid " + property + "='" + binding
                    + "': " + e.getMessage());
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

        // HOTKEYS SECTION
        HotKeyState state = hotkeyState;
        if (state != null) {
            HotKeyState.HotKeyConfiguration config = state.getConfig();
            p.setProperty("hotkey_stop_replay", config.getStopReplay());
            p.setProperty("hotkey_approve_popup", config.getApprovePopup());
            p.setProperty("hotkey_dismiss_popup", config.getDismissPopup());
        }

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

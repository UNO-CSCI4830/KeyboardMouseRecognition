import java.io.IOException;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.Files;
import java.nio.file.Path;
import com.github.kwhat.jnativehook.GlobalScreen;

public class Main {
    private static Path dataDir() {
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        if (windows) {
            String base = System.getenv("LOCALAPPDATA");
            if (base != null && !base.isBlank()) {
                return Path.of(base, "AutomationAssistant");
            }
        } else {
            String xdg = System.getenv("XDG_DATA_HOME");
            if (xdg != null && !xdg.isBlank()) {
                return Path.of(xdg, "automation-assistant");
            }
            return Path.of(System.getProperty("user.home"), ".local", "share", "automation-assistant");
        }
        return Path.of(System.getProperty("user.home"), ".automation-assistant"); // fallback
    }

    private static final Path DB_PATH = dataDir().resolve("automation.db");

    public static void main(String[] args) throws IOException {
		// ensure everything goes in appdata
	    System.setProperty("jnativehook.lib.path", dataDir().resolve("native").toString());
        Files.createDirectories(dataDir().resolve("native"));

        // Initialize Swing UI components to not look terrible
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");

        // Data folder (owner-only on *nix for security purposes)
        Files.createDirectories(DB_PATH.getParent());
        try {
            Files.setPosixFilePermissions(DB_PATH.getParent(), PosixFilePermissions.fromString("rwx------"));
        } catch (UnsupportedOperationException ignored) {}

        // Core data/storage component
        SequenceStore sequenceStore = new SequenceStore(DB_PATH.toString());
        Runtime.getRuntime().addShutdownHook(new Thread(() -> sequenceStore.close()));

        // Input capture
        InputTracker inputTracker = new InputTracker();
        HotKeyState hotkeyState = new HotKeyState();
        HotKeyListener hotkeyListener = new HotKeyListener(hotkeyState);

        // User interface
        NotifPopup notifPopup = new NotifPopup(inputTracker, hotkeyState);

        // Business logic
        SequenceLearner sequenceLearner = new SequenceLearner(sequenceStore);
        PatternDetector patternDetector = new PatternDetector(sequenceStore, inputTracker);
        ReplayEngine replayEngine = new ReplayEngine(hotkeyState);
        SuggestionEngine suggestionEngine = new SuggestionEngine(sequenceStore);

        // Saved settings (config.ini).
        boolean firstRun = !Files.exists(Config.path());
        Config.load(notifPopup, inputTracker, sequenceLearner, patternDetector);

        // Settings Page (opens when config.ini missing and/or --settings)
        SettingsPage settingsPage = new SettingsPage(notifPopup, inputTracker, sequenceLearner, patternDetector, hotkeyState);
        if (firstRun && !java.util.Arrays.asList(args).contains("--settings")) {
            settingsPage.show();
        }
        for (String arg : args) {
            if (arg.equals("--settings")) {
                settingsPage.show();
            }
        }
        // Tray Icon (for settings and killing the program)
        new TrayMenu(settingsPage, inputTracker).install();


        // Application coordinator
        Controller controller = new Controller(
                patternDetector, replayEngine, notifPopup, inputTracker,
                suggestionEngine, sequenceStore, sequenceLearner);

        inputTracker.setListener(controller::handleAction);
        System.out.println("Automation Assistant Started");
        inputTracker.start();
        GlobalScreen.addNativeKeyListener(hotkeyListener);
    }
}

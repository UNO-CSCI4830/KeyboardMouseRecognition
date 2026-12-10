import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import javax.swing.JOptionPane;
import com.github.kwhat.jnativehook.NativeInputEvent;
import com.github.kwhat.jnativehook.GlobalScreen;
import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;
import com.github.kwhat.jnativehook.keyboard.NativeKeyListener;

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
        // Input capture
        InputTracker inputTracker = new InputTracker();
        HotKeyState hotkeyState = new HotKeyState();
        //notif popup
        NotifPopup notifPopup = new NotifPopup(inputTracker, hotkeyState);
        // Database password: use --password VALUE / --password=VALUE or popup
        char[] databasePassword;
        try {
            databasePassword = passwordFromArguments(args);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.err.println("Usage: java -jar automation-assistant.jar [--password <value>]");
            return;
        }
        if (databasePassword == null) {
            if (GraphicsEnvironment.isHeadless()) {
                System.err.println(
                        "No database password was supplied and the password dialog is unavailable. "
                                + "Run with --password <value>.");
                return;
            }
            boolean newDatabase = !Files.exists(DB_PATH) || Files.size(DB_PATH) == 0;
            databasePassword = newDatabase
                    ? PasswordPopup.askNewPassword("Create a password for your automation database:")
                    : PasswordPopup.askPassword("Enter the password for your automation database:");
        }
        if (databasePassword == null) {
            System.out.println("Database password prompt cancelled; exiting.");
            return;
        }

        // DO NOT SAVE PASSWORD IN CONFIG INI!
        SequenceStore sequenceStore;
        try {
            sequenceStore = new SequenceStore(DB_PATH.toString(), databasePassword);
        } catch (RuntimeException e) {
            // print decrypt errors
            for (Throwable t = e; t != null; t = t.getCause()) {
                System.err.println("[Database] " + t);
            }
            if (!GraphicsEnvironment.isHeadless()) {
                JOptionPane.showMessageDialog(
                        null,
                        e.getMessage() + (e.getCause() != null ? "\n\n" + e.getCause().getMessage() : ""),
                        "Automation Assistant — Database Error",
                        JOptionPane.ERROR_MESSAGE);
            }
            return;
        } finally {
            Arrays.fill(databasePassword, '\0');
        }
        Runtime.getRuntime().addShutdownHook(new Thread(sequenceStore::close));
        SettingsPage.applyDefaults(hotkeyState); // defaults live in SettingsPage
        Config.setHotKeyState(hotkeyState);      // before Config.load, or hotkeys aren't read/written


        // Business logic
        SequenceLearner sequenceLearner = new SequenceLearner(sequenceStore);
        PatternDetector patternDetector = new PatternDetector(sequenceStore, inputTracker);
        ReplayEngine replayEngine = new ReplayEngine(hotkeyState);
        SuggestionEngine suggestionEngine = new SuggestionEngine(sequenceStore);

        // Saved settings (config.ini).
        boolean firstRun = !Files.exists(Config.path());
        Config.load(notifPopup, inputTracker, sequenceLearner, patternDetector);

        // Settings Page (opens when config.ini missing and/or --settings)
        SettingsPage settingsPage = new SettingsPage(
                notifPopup, inputTracker, sequenceLearner, patternDetector, hotkeyState);
        if (firstRun && !Arrays.asList(args).contains("--settings")) {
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

        // Hotkeys: every key press goes to HotKeyState, which checks it against the bindings
        NativeKeyListener hotkeyListener = new NativeKeyListener() {
            @Override
            public void nativeKeyPressed(NativeKeyEvent e) {
                int modifiers = e.getModifiers();
                hotkeyState.handleKeyPressed(e.getKeyCode(),
                        (modifiers & NativeInputEvent.CTRL_MASK) != 0,
                        (modifiers & NativeInputEvent.SHIFT_MASK) != 0,
                        (modifiers & NativeInputEvent.ALT_MASK) != 0,
                        (modifiers & NativeInputEvent.META_MASK) != 0);
            }
        };

        inputTracker.start();
        GlobalScreen.addNativeKeyListener(hotkeyListener);

        System.out.println("Automation Assistant Started");
    }

     // Supports both --password VALUE and --password=VALUE
    private static char[] passwordFromArguments(String[] args) {
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg.startsWith("--password=")) {
                String value = arg.substring("--password=".length());
                args[i] = "--password=";
                if (value.isEmpty()) {
                    throw new IllegalArgumentException("--password requires a non-empty value.");
                }
                return value.toCharArray();
            }
            if ("--password".equals(arg)) {
                if (i + 1 >= args.length || args[i + 1].startsWith("--")) {
                    throw new IllegalArgumentException("Usage: --password <value>");
                }
                String value = args[i + 1];
                args[i + 1] = "";
                if (value.isEmpty()) {
                    throw new IllegalArgumentException("--password requires a non-empty value.");
                }
                return value.toCharArray();
            }
        }
        return null;
    }
}

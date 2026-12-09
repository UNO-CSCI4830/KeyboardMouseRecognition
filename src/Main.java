import com.github.kwhat.jnativehook.GlobalScreen;
public class Main {

    public static void main(String[] args) {
        // Initialize Swing UI components to not look terrible
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        // Core data/storage component
        SequenceStore sequenceStore = new SequenceStore("automation.db");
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

        // Settings Page
        SettingsPage settingsPage = new SettingsPage(notifPopup, inputTracker, sequenceLearner, patternDetector);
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

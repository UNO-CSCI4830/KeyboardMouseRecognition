public class Main {

    public static void main(String[] args) {
        // Initialize Swing UI components to not look terrible
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        // Core data/storage component
        SequenceStore sequenceStore = new SequenceStore("automation.db");
        Runtime.getRuntime().addShutdownHook(new Thread(() -> sequenceStore.close()));

        // User interface
        NotifPopup notifPopup = new NotifPopup();

        // Input capture
        InputTracker inputTracker = new InputTracker();

        // Business logic
        SequenceLearner sequenceLearner = new SequenceLearner(sequenceStore); 
        PatternDetector patternDetector = new PatternDetector(sequenceStore, inputTracker);
        ReplayEngine replayEngine = new ReplayEngine();
        SuggestionEngine suggestionEngine = new SuggestionEngine(sequenceStore);

        // Application coordinator
        Controller controller = new Controller(
                patternDetector, replayEngine, notifPopup, inputTracker,
                suggestionEngine, sequenceStore, sequenceLearner);

        inputTracker.setListener(controller::handleAction);
        System.out.println("Automation Assistant Started");
        inputTracker.start();
    }
}
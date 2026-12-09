import java.util.List;

public class Controller {

    private InputTracker inputTracker;
    private PatternDetector patternDetector;
    private ReplayEngine replayEngine;
    private NotifPopup notifPopup;
    private SuggestionEngine suggestionEngine;
    private final SequenceStore sequenceStore;
    private SequenceLearner sequenceLearner; 

    public Controller(PatternDetector patternDetector, ReplayEngine replayEngine,
                      NotifPopup notifPopup, InputTracker inputTracker,
                      SuggestionEngine suggestionEngine, SequenceStore sequenceStore, SequenceLearner sequenceLearner) {
        this.patternDetector = patternDetector;
        this.replayEngine = replayEngine;
        this.notifPopup = notifPopup;
        this.inputTracker = inputTracker;
        this.suggestionEngine = suggestionEngine;
        this.sequenceStore = sequenceStore;
        this.sequenceLearner = sequenceLearner; 
    }

    // This should be called by InputTracker and pass the Action Object created from user input.
    public void handleAction(Action action) {

        List<Sequence> matches = patternDetector.processActionMatches(action);
        Sequence match = suggestionEngine.chooseBestMatch(matches);
        sequenceLearner.learn(inputTracker.getRecentActions(sequenceLearner.getMaxSequenceLength()));

        if (match == null) {
            return;
        }

        int matchedLength = patternDetector.getMatchLength(match);
        inputTracker.setPaused(true);

        // Make the Notification for approval show up, and return true or false to whether user wants automation
        try {
            boolean approved = notifPopup.show(match);

            /** If true, ReplayEngine will replay the remaining actions in the matched sequence.
             * .getMatchLength() or an equivalent method in PatternDetector will get the length of the prefix of the sequence.
             * Which is then used to determine what section of the sequence is the remainder and should be executed.
             * See Method on Line 69 of Sequence.
             * This means PatternDetector should have a buffer (current list) of actions,
             * The buffer should also be cleared on approval (but not on dismissal)
             * inputTracker.setPaused(true) makes it so user inputs are not recorded during replay.
             * Setting it to false resumes recording user inputs.
             */
            if (approved) {
                sequenceStore.recordApproval(match.getId());
                replayEngine.replay(match.getRemainingActions(matchedLength));
                patternDetector.clearBuffer();
            } else {
                sequenceStore.recordDismissal(match.getId());
            }
        } finally {
            inputTracker.setPaused(false);
        }
    }
}
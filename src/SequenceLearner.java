import java.util.ArrayList;
import java.util.List;

// Finds repeated action sequences in the input stream
public class SequenceLearner {

    // 36 actions to save a sequence (PatternDetector matches on 12)
    private static volatile int MIN_SEQUENCE_LENGTH = 36;

    // longest sequence we look for, also how many recent actions Controller passes in
    // needs to stay <= InputTracker.MAX_RECORDED
    public static volatile int MAX_SEQUENCE_LENGTH = 80;

    private final SequenceStore sequenceStore;
    public int getMinSequenceLength() {
        return MIN_SEQUENCE_LENGTH;
    }

    public void setMinSequenceLength(int l) {
        if (l <= 0) {
            throw new IllegalArgumentException("Min must be positive: " + l);
        }
        MIN_SEQUENCE_LENGTH = l;
    }
    public int getMaxSequenceLength() {
        return MAX_SEQUENCE_LENGTH;
    }
    public void setMaxSequenceLength(int l) {
        if (l <= 0 || l > InputTracker.MAX_RECORDED) {
            throw new IllegalArgumentException(
                    "Max must be between 1 and " + InputTracker.MAX_RECORDED + ": " + l);
        }
        MAX_SEQUENCE_LENGTH = l;
    }

    public SequenceLearner(SequenceStore sequenceStore) {
        if (sequenceStore == null) {
            throw new IllegalArgumentException("Sequence store cannot be null");
        }
        this.sequenceStore = sequenceStore;
    }

    public boolean isLongEnough(Sequence sequence) {
        return sequence.size() >= MIN_SEQUENCE_LENGTH;
    }

    // same actions in the same order (Action.equals ignores timing)
    public boolean isDuplicate(Sequence sequence) {
        return findSaved(sequence) != null;
    }

    // the saved sequence with the same actions, or null if there isn't one
    public Sequence findSaved(Sequence sequence) {
        for (Sequence saved : sequenceStore.getSequences()) {
            if (saved.size() == sequence.size()
                    && saved.getActions().equals(sequence.getActions())) {
                return saved;
            }
        }
        return null;
    }

    // called on every input with the most recent actions (oldest first, newest last)
    // checks every sequence that ends on the newest action, from MIN to MAX long
    // older end points were already checked on earlier inputs, so every start and end
    // gets checked exactly once and occurrences don't get counted twice
    // returns true if at least one new sequence was saved
    public boolean learn(List<Action> recentActions) {
        if (recentActions == null) {
            throw new IllegalArgumentException("Actions cannot be null");
        }

        int end = recentActions.size();
        int longest = Math.min(MAX_SEQUENCE_LENGTH, end);
        List<Sequence> newSequences = new ArrayList<>();

        for (int length = MIN_SEQUENCE_LENGTH; length <= longest; length++) {
            Sequence sequence = new Sequence(recentActions.subList(end - length, end));
            Sequence saved = findSaved(sequence);

            if (saved == null) {
                newSequences.add(sequence);
            } else {
                sequenceStore.incrementOccurrences(saved.getId());
            }
        }

        // saved all at once so it's one database transaction per input
        sequenceStore.saveSequences(newSequences);
        return !newSequences.isEmpty();
    }
}

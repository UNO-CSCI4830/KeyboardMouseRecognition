import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class PatternDetector {
    private static volatile int MIN_MATCH_LENGTH = 12;

    private final SequenceStore sequenceStore;
    private final InputTracker inputTracker;
    private final List<Action> buffer = new ArrayList<>();
    private final Map<Sequence, Integer> matchLengths = new LinkedHashMap<>();

    public int getMinMatchLength() {
        return MIN_MATCH_LENGTH;
    }
    public void setMinMatchLength(int l) {
        if (l <= 0) {
            throw new IllegalArgumentException("Min match length must be positive: " + l);
        }
        MIN_MATCH_LENGTH = l;
    }

    public PatternDetector(SequenceStore sequenceStore, InputTracker inputTracker) {
        if (sequenceStore == null) {
            throw new IllegalArgumentException("Sequence store cannot be null");
        }
        if (inputTracker == null) {
            throw new IllegalArgumentException("Input tracker cannot be null");
        }

        this.sequenceStore = sequenceStore;
        this.inputTracker = inputTracker;
    }

    public List<Sequence> processActionMatches(Action action) {
        if (action == null) {
            throw new IllegalArgumentException("Action cannot be null");
        }

        // Keeps the action in the buffer even when a held key blocks suggestions.
        buffer.add(action);
        matchLengths.clear();

        if (!inputTracker.isKeyboardIdle()) {
            return new ArrayList<>();
        }

        List<Sequence> savedSequences = sequenceStore.getActiveSequences();
        int firstMatchingStart = buffer.size();

        for (int start = 0; start < buffer.size(); start++) {
            List<Action> prefix = buffer.subList(start, buffer.size());

            for (Sequence sequence : savedSequences) {
                if (!sequence.startsWith(prefix)) {
                    continue;
                }

                firstMatchingStart = Math.min(firstMatchingStart, start);

                if (prefix.size() >= MIN_MATCH_LENGTH) {
                    matchLengths.putIfAbsent(sequence, prefix.size());
                }
            }
        }

        // Remove the oldest action until the buffer can start a saved sequence.
        buffer.subList(0, firstMatchingStart).clear();

        for (Sequence sequence : matchLengths.keySet()) {
            sequenceStore.recordDetection(sequence.getId());
        }

        return new ArrayList<>(matchLengths.keySet());
    }

    public int getMatchLength(Sequence sequence) {
        Integer length = matchLengths.get(sequence);
        if (length == null) {
            throw new IllegalArgumentException("Sequence is not a current match");
        }
        return length;
    }

    public void clearBuffer() {
        buffer.clear();
        matchLengths.clear();
    }
}
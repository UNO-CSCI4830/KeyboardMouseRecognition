import java.awt.event.KeyEvent;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PatternDetectorTest {

    @TempDir
    Path tempDirectory;

    private SequenceStore store;
    private PatternDetector detector;

    @BeforeEach
    void setUp() {
        store = new SequenceStore(tempDirectory.resolve("automation.db").toString());
        detector = new PatternDetector(store, new InputTracker());
    }

    @AfterEach
    void tearDown() {
        if (store != null) {
            store.close();
        }
    }

    @Test
    void processActionMatchesRequiresAtLeast12Actions() {
        int savedId = saveWorkflow("A".repeat(36) + "B");

        for (int i = 1; i <= 11; i++) {
            assertTrue(detector.processActionMatches(keyPress('A')).isEmpty(),
                    "Unexpected match after " + i + " actions");
        }

        List<Sequence> matches = detector.processActionMatches(keyPress('A'));

        assertEquals(List.of(savedId), matchIds(matches));
    }

    @Test
    void processActionMatchesCountsOverlappingPrefixesOnce() {
        int savedId = saveWorkflow("A".repeat(36) + "B");

        sendActions("A".repeat(12));
        int detectionsBefore = store.getSequenceStats(savedId).getDetectionCount();

        List<Sequence> matches = detector.processActionMatches(keyPress('A'));

        assertEquals(List.of(savedId), matchIds(matches));
        assertEquals(detectionsBefore + 1,
                store.getSequenceStats(savedId).getDetectionCount());
    }

    @Test
    void processActionMatchesRejectsNull() {
        assertThrows(IllegalArgumentException.class,
                () -> detector.processActionMatches(null));
    }

    @Test
    void getMatchLengthReturnsTheLengthForEachCandidate() {
        int earlierId = saveWorkflow("A" + "B".repeat(36) + "C");
        int laterId = saveWorkflow("B".repeat(36) + "D");

        List<Sequence> matches = sendActions("A" + "B".repeat(12));

        assertEquals(2, matches.size());
        Sequence earlierMatch = findMatch(matches, earlierId);
        Sequence laterMatch = findMatch(matches, laterId);
        assertEquals(13, detector.getMatchLength(earlierMatch));
        assertEquals(12, detector.getMatchLength(laterMatch));
        assertThrows(IllegalArgumentException.class,
                () -> detector.getMatchLength(new Sequence()));
    }

    @Test
    void clearBufferRemovesTheCurrentMatchAndBufferedActions() {
        int savedId = saveWorkflow("A".repeat(36) + "B");
        List<Sequence> matches = sendActions("A".repeat(12));
        Sequence currentMatch = findMatch(matches, savedId);

        detector.clearBuffer();

        assertThrows(IllegalArgumentException.class,
                () -> detector.getMatchLength(currentMatch));
        assertTrue(detector.processActionMatches(keyPress('A')).isEmpty());
    }

    private int saveWorkflow(String keys) {
        Sequence sequence = new Sequence();
        for (char key : keys.toCharArray()) {
            sequence.addAction(keyPress(key));
        }
        store.saveSequence(sequence);
        store.incrementOccurrences(sequence.getId());
        return sequence.getId();
    }

    private List<Sequence> sendActions(String keys) {
        List<Sequence> matches = List.of();
        for (char key : keys.toCharArray()) {
            matches = detector.processActionMatches(keyPress(key));
        }
        return matches;
    }

    private static List<Integer> matchIds(List<Sequence> matches) {
        return matches.stream().map(Sequence::getId).toList();
    }

    private static Sequence findMatch(List<Sequence> matches, int id) {
        return matches.stream()
                .filter(sequence -> sequence.getId() == id)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing match for sequence " + id));
    }

    private static Action keyPress(char key) {
        return new Action(ActionType.KEY_PRESS, String.valueOf(key),
                KeyEvent.getExtendedKeyCodeForChar(key), 0L);
    }
}
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChooseBestMatchTest {

    @Test
    void chooseBestMatchReturnsNullForNoMatches() {
        SuggestionEngine engine = new SuggestionEngine();

        assertNull(engine.chooseBestMatch(null));
        assertNull(engine.chooseBestMatch(List.of()));
        assertNull(engine.chooseBestMatch(Arrays.asList(null, null)));
    }

    @Test
    void chooseBestMatchPrefersLongestThenBetterFeedback(@TempDir Path testDir) {
        SequenceStore store = new SequenceStore(testDir.resolve("suggestions.db").toString());
        try {
            Sequence shorter = sequenceWithActions(1);
            Sequence longer = sequenceWithActions(2);
            Sequence lessApproved = sequenceWithActions(2);
            Sequence moreApproved = sequenceWithActions(2);
            store.saveSequence(shorter);
            store.saveSequence(longer);
            store.saveSequence(lessApproved);
            store.saveSequence(moreApproved);

            SuggestionEngine engine = new SuggestionEngine(store);
            assertSame(longer, engine.chooseBestMatch(Arrays.asList(shorter, null, longer)));

            store.recordDismissal(lessApproved.getId());
            store.recordApproval(moreApproved.getId());
            assertSame(moreApproved,
                    engine.chooseBestMatch(List.of(lessApproved, moreApproved)));
        } finally {
            store.close();
        }
    }

    private Sequence sequenceWithActions(int count) {
        Sequence sequence = new Sequence();
        for (int i = 0; i < count; i++) {
            sequence.addAction(new Action(ActionType.KEY_PRESS, "KEY" + i));
        }
        return sequence;
    }
}

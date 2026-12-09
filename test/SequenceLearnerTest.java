import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SequenceLearnerTest {

    @TempDir
    Path tempDir;

    private SequenceStore store;
    private SequenceLearner learner;

    @BeforeEach
    void setUp() {
        // fresh empty database for every test
        store = new SequenceStore(tempDir.resolve("test.db").toString());
        learner = new SequenceLearner(store);
    }

    @AfterEach
    void tearDown() {
        store.close();
    }

    // count fake key presses of the same key
    private List<Action> makeActions(int count, String key) {
        List<Action> actions = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            actions.add(new Action(ActionType.KEY_PRESS, key));
        }
        return actions;
    }

    @Nested
    @DisplayName("isLongEnough()")
    class IsLongEnough {

        @Test
        void returnsFalseWhenOneShortOfMinimum() {
            assertFalse(learner.isLongEnough(new Sequence(makeActions(35, "A"))));
        }

        @Test
        void returnsTrueAtExactMinimum() {
            assertTrue(learner.isLongEnough(new Sequence(makeActions(36, "A"))));
        }

        @Test
        void returnsTrueAboveMinimum() {
            assertTrue(learner.isLongEnough(new Sequence(makeActions(50, "A"))));
        }
    }

    @Nested
    @DisplayName("isDuplicate()")
    class IsDuplicate {

        @Test
        void returnsFalseWhenStoreIsEmpty() {
            assertFalse(learner.isDuplicate(new Sequence(makeActions(36, "A"))));
        }

        @Test
        void returnsTrueWhenSameActionsAlreadySaved() {
            store.saveSequence(new Sequence(makeActions(36, "A")));
            assertTrue(learner.isDuplicate(new Sequence(makeActions(36, "A"))));
        }

        @Test
        void returnsFalseWhenSavedActionsAreDifferent() {
            store.saveSequence(new Sequence(makeActions(36, "A")));
            assertFalse(learner.isDuplicate(new Sequence(makeActions(36, "B"))));
        }
    }

    @Nested
    @DisplayName("learn()")
    class Learn {

        @Test
        void savesSequenceThatIsLongEnoughAndNew() {
            assertTrue(learner.learn(makeActions(36, "A")));
            assertEquals(1, store.getSequences().size());
        }

        @Test
        void rejectsSequenceThatIsTooShort() {
            assertFalse(learner.learn(makeActions(35, "A")));
            assertEquals(0, store.getSequences().size());
        }

        @Test
        void rejectsDuplicateSequence() {
            learner.learn(makeActions(36, "A"));
            assertFalse(learner.learn(makeActions(36, "A")));
            assertEquals(1, store.getSequences().size());
        }
    }
}

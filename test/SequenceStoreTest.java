import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

public class SequenceStoreTest {

    private static final String TEST_DB = "saveSequenceTest.db";

    @AfterEach
    void cleanup() throws Exception {
        Files.deleteIfExists(Path.of(TEST_DB));
    }

    @Test
    void saveSequence_StoresAndRetrievesSequence() {

        SequenceStore store = new SequenceStore(TEST_DB);
        try {
            Sequence original = new Sequence();

            original.addAction(new Action(ActionType.KEY_PRESS, "A"));
            original.addAction(new Action(ActionType.KEY_RELEASE, "A"));
            original.addAction(new Action(ActionType.MOUSE_CLICK,"LEFT@500,300"));
            original.addAction(new Action(ActionType.MOUSE_SCROLL,"1"));

            store.saveSequence(original);

            assertTrue(original.getId() > 0, "Saved sequence should receive a database ID");

            Sequence retrieved = store.getSequence(original.getId());

            assertNotNull(retrieved);

            assertEquals(
                    original.getActions(),
                    retrieved.getActions(),
                    "Retrieved sequence should match saved sequence"
            );
        } finally {
            store.close();
        }
    }

    @Test
    void deleteSequence_RemovesStoredSequence() {

        SequenceStore store = new SequenceStore(TEST_DB);
        try {
            Sequence sequence = new Sequence();

            sequence.addAction(new Action(ActionType.KEY_PRESS, "A"));
            sequence.addAction(new Action(ActionType.KEY_RELEASE, "A"));
            sequence.addAction(new Action(ActionType.KEY_PRESS, "B"));
            sequence.addAction(new Action(ActionType.KEY_RELEASE, "B"));

            store.saveSequence(sequence);

            int id = sequence.getId();

            assertTrue(store.getSequences().stream().anyMatch(s -> s.getId() == id));

            store.deleteSequence(id);

            assertFalse(store.getSequences().stream().anyMatch(s -> s.getId() == id),"Deleted sequence should not remain in cache");
        } finally {
            store.close();
        }
    }

    @Test
    void recordApproval_IncrementsApprovalCount() {

        SequenceStore store = new SequenceStore(TEST_DB);
        try {
            Sequence sequence = new Sequence();

            sequence.addAction(new Action(ActionType.KEY_PRESS, "A"));
            sequence.addAction(new Action(ActionType.KEY_RELEASE, "A"));
            sequence.addAction(new Action(ActionType.KEY_PRESS, "B"));
            sequence.addAction(new Action(ActionType.KEY_RELEASE, "B"));

            store.saveSequence(sequence);

            store.recordApproval(sequence.getId());

            SequenceStats stats = store.getSequenceStats(sequence.getId());

            assertEquals(1, stats.getApprovalCount());
        } finally {
            store.close();
        }
    }

    @Test
    void recordDismissal_IncrementsDismissalCount() {

        SequenceStore store = new SequenceStore(TEST_DB);
        try {
            Sequence sequence = new Sequence();

            sequence.addAction(new Action(ActionType.KEY_PRESS, "A"));
            sequence.addAction(new Action(ActionType.KEY_RELEASE, "A"));
            sequence.addAction(new Action(ActionType.KEY_PRESS, "B"));
            sequence.addAction(new Action(ActionType.KEY_RELEASE, "B"));

            store.saveSequence(sequence);

            SequenceStats before = store.getSequenceStats(sequence.getId());

            assertEquals(0, before.getDismissalCount());

            store.recordDismissal(sequence.getId());

            SequenceStats after = store.getSequenceStats(sequence.getId());

            assertEquals(1,after.getDismissalCount(),"Dismissal count should increase by one");
        } finally {
            store.close();
        }
    }

    @Test
    void recordDetection_IncrementsDetectionCount() {

        SequenceStore store = new SequenceStore(TEST_DB);
        try {
            Sequence sequence = new Sequence();

            sequence.addAction(new Action(ActionType.KEY_PRESS, "A"));
            sequence.addAction(new Action(ActionType.KEY_RELEASE, "A"));
            sequence.addAction(new Action(ActionType.KEY_PRESS, "B"));
            sequence.addAction(new Action(ActionType.KEY_RELEASE, "B"));

            store.saveSequence(sequence);

            SequenceStats before =
                    store.getSequenceStats(sequence.getId());

            assertEquals(0, before.getDetectionCount());

            store.recordDetection(sequence.getId());

            SequenceStats after =
                    store.getSequenceStats(sequence.getId());

            assertEquals(1,after.getDetectionCount(),"Detection count should increase by one");
        } finally {
            store.close();
        }
    }

}
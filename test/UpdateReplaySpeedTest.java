import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UpdateReplaySpeedTest {

    @Test
    void updateReplaySpeedPersistsValidSpeedAndRejectsInvalidSpeed(@TempDir Path testDir) {
        SequenceStore store = new SequenceStore(testDir.resolve("replay-speed.db").toString());
        try {
            Sequence sequence = new Sequence();
            sequence.addAction(new Action(ActionType.KEY_PRESS, "A"));
            store.saveSequence(sequence);

            assertEquals(1.5, store.getSequenceStats(sequence.getId()).getReplaySpeed(), 0.0);

            store.updateReplaySpeed(sequence.getId(), 2.25);
            assertEquals(2.25, store.getSequenceStats(sequence.getId()).getReplaySpeed(), 0.0);

            assertThrows(RuntimeException.class,
                    () -> store.updateReplaySpeed(sequence.getId(), -1.0));
            assertEquals(2.25, store.getSequenceStats(sequence.getId()).getReplaySpeed(), 0.0);
        } finally {
            store.close();
        }
    }
}

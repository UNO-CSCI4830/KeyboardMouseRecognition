import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MakeSequenceTest {

    @Test
    void makeSequenceReturnsRecordedActionsAndClearsRecording() {
        InputTracker tracker = new InputTracker();
        Action first = new Action(ActionType.KEY_PRESS, "A", 65, 100L, 10, "Editor");
        Action second = new Action(ActionType.KEY_RELEASE, "A", 65, 120L, 20, "Editor");
        tracker.record(first);
        tracker.record(second);

        Sequence sequence = tracker.makeSequence();

        assertEquals(2, sequence.size());
        assertEquals(first, sequence.getActions().get(0));
        assertEquals(second, sequence.getActions().get(1));
        assertEquals(0, sequence.getActions().get(0).getDelayMs());
        assertEquals(20, sequence.getActions().get(1).getDelayMs());
        assertEquals(0, tracker.getRecordedActions().size());
        assertEquals(0, tracker.makeSequence().size());
    }
}

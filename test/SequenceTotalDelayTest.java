import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class SequenceTotalDelayTest {

    // fake key press with a set delay in ms
    private Action actionWithDelay(int delayMs) {
        return new Action(ActionType.KEY_PRESS, "A", 0, delayMs, "");
    }

    @Nested
    @DisplayName("getTotalDelayMs()")
    class GetTotalDelayMs {

        @Test
        void returnsZeroForEmptySequence() {
            assertEquals(0, new Sequence().getTotalDelayMs());
        }

        @Test
        void addsUpDelaysAfterTheFirstAction() {
            Sequence sequence = new Sequence();
            sequence.addAction(actionWithDelay(100)); // first action, delay becomes 0
            sequence.addAction(actionWithDelay(200));
            sequence.addAction(actionWithDelay(300));
            assertEquals(500, sequence.getTotalDelayMs());
        }

        @Test
        void ignoresDelayOfSingleFirstAction() {
            Sequence sequence = new Sequence();
            sequence.addAction(actionWithDelay(250));
            assertEquals(0, sequence.getTotalDelayMs());
        }

        @Test
        void returnsZeroWhenAllDelaysAreZero() {
            Sequence sequence = new Sequence();
            sequence.addAction(actionWithDelay(0));
            sequence.addAction(actionWithDelay(0));
            assertEquals(0, sequence.getTotalDelayMs());
        }
    }
}

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

// Tests for Sequence.addAction()
// The first action's delay should be 0, the rest keep theirs, and null isn't allowed
public class SequenceAddActionTest {

    private Action key(String value, int delayMs) {
        return new Action(ActionType.KEY_PRESS, value, 65, delayMs, "Notepad");
    }

    @Test
    public void addsActionsInOrder() {
        Sequence sequence = new Sequence();

        sequence.addAction(key("A", 0));
        sequence.addAction(key("B", 100));
        sequence.addAction(key("C", 200));

        List<Action> actions = sequence.getActions();
        assertEquals(3, sequence.size());
        assertEquals("A", actions.get(0).getValue());
        assertEquals("B", actions.get(1).getValue());
        assertEquals("C", actions.get(2).getValue());
    }

    // the first action shouldn't wait on something from before the sequence
    @Test
    public void firstActionDelayIsReset() {
        Sequence sequence = new Sequence();

        sequence.addAction(key("A", 1500));

        assertEquals(0, sequence.getActions().get(0).getDelayMs());
    }

    // resetting the delay shouldn't change anything else
    @Test
    public void firstActionKeepsOtherFields() {
        Sequence sequence = new Sequence();

        sequence.addAction(key("A", 1500));

        Action first = sequence.getActions().get(0);
        assertEquals(ActionType.KEY_PRESS, first.getType());
        assertEquals("A", first.getValue());
        assertEquals("Notepad", first.getWindowInfo());
    }

    @Test
    public void laterActionsKeepDelay() {
        Sequence sequence = new Sequence();

        sequence.addAction(key("A", 1500));
        sequence.addAction(key("B", 250));
        sequence.addAction(key("C", 40));

        assertEquals(250, sequence.getActions().get(1).getDelayMs());
        assertEquals(40, sequence.getActions().get(2).getDelayMs());
        assertEquals(290, sequence.getTotalDelayMs());
    }

    // if the delay is already 0 it doesn't need a copy
    @Test
    public void firstActionWithZeroDelayIsUnchanged() {
        Sequence sequence = new Sequence();
        Action first = key("A", 0);

        sequence.addAction(first);

        assertSame(first, sequence.getActions().get(0));
    }

    // the list constructor goes through addAction too
    @Test
    public void listConstructorResetsFirstDelay() {
        Sequence sequence = new Sequence(List.of(key("A", 800), key("B", 120)));

        assertEquals(0, sequence.getActions().get(0).getDelayMs());
        assertEquals(120, sequence.getActions().get(1).getDelayMs());
    }

    @Test
    public void nullIsRejected() {
        Sequence sequence = new Sequence();
        sequence.addAction(key("A", 0));

        assertThrows(IllegalArgumentException.class, () -> sequence.addAction(null));
        assertEquals(1, sequence.size());
    }

    // getActions is read-only, so addAction is the only way to add
    @Test
    public void actionsListIsReadOnly() {
        Sequence sequence = new Sequence();
        sequence.addAction(key("A", 0));

        assertThrows(UnsupportedOperationException.class,
                () -> sequence.getActions().add(key("B", 0)));
        assertEquals(1, sequence.size());
    }
}

import java.awt.event.KeyEvent;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class SequenceTest2 {

    @Test
    void getRemainingActionsReturnsTheSuffixInOrder() {
        Action a = keyPress('A');
        Action b = keyPress('B');
        Action c = keyPress('C');
        Action d = keyPress('D');
        Sequence sequence = new Sequence(List.of(a, b, c, d));

        assertEquals(List.of(c, d), sequence.getRemainingActions(2));
    }

    @Test
    void getRemainingActionsAtZeroReturnsAllActions() {
        Action a = keyPress('A');
        Action b = keyPress('B');
        Sequence sequence = new Sequence(List.of(a, b));

        assertEquals(List.of(a, b), sequence.getRemainingActions(0));
    }

    @Test
    void getRemainingActionsAtTheEndReturnsAnEmptyList() {
        Sequence sequence = new Sequence(List.of(keyPress('A'), keyPress('B')));

        assertEquals(List.of(), sequence.getRemainingActions(sequence.size()));
    }

    private static Action keyPress(char key) {
        return new Action(ActionType.KEY_PRESS, String.valueOf(key),
                KeyEvent.getExtendedKeyCodeForChar(key), 0L);
    }
}

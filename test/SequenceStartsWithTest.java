import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Tests for Sequence.startsWith()
// PatternDetector uses this to check if the user's recent actions start a saved sequence
public class SequenceStartsWithTest {

    private Action press(String value) {
        return new Action(ActionType.KEY_PRESS, value, 65, 0, "");
    }

    private Action release(String value) {
        return new Action(ActionType.KEY_RELEASE, value, 65, 0, "");
    }

    // saved sequence: CTRL down, C down, C up, CTRL up
    private Sequence copySequence() {
        Sequence sequence = new Sequence();
        sequence.addAction(press("CTRL"));
        sequence.addAction(press("C"));
        sequence.addAction(release("C"));
        sequence.addAction(release("CTRL"));
        return sequence;
    }

    @Test
    public void matchingFirstAction() {
        assertTrue(copySequence().startsWith(List.of(press("CTRL"))));
    }

    @Test
    public void matchingSeveralActions() {
        List<Action> prefix = List.of(press("CTRL"), press("C"), release("C"));

        assertTrue(copySequence().startsWith(prefix));
    }

    // timing and window don't matter
    @Test
    public void timingAndWindowDoNotMatter() {
        List<Action> prefix = List.of(
                new Action(ActionType.KEY_PRESS, "CTRL", 17, 2000, "Notepad"),
                new Action(ActionType.KEY_PRESS, "C", 67, 5, "Notepad"));

        assertTrue(copySequence().startsWith(prefix));
    }

    @Test
    public void wrongFirstAction() {
        assertFalse(copySequence().startsWith(List.of(press("C"))));
    }

    @Test
    public void mismatchLaterInPrefix() {
        List<Action> prefix = List.of(press("CTRL"), press("V"));

        assertFalse(copySequence().startsWith(prefix));
    }

    // pressing C again instead of releasing it
    @Test
    public void sameKeyDifferentTypeDoesNotMatch() {
        List<Action> prefix = List.of(press("CTRL"), press("C"), press("C"));

        assertFalse(copySequence().startsWith(prefix));
    }

    // if the user already did every step there's nothing left to replay
    @Test
    public void wholeSequenceIsNotAPrefix() {
        Sequence sequence = copySequence();

        assertFalse(sequence.startsWith(new ArrayList<>(sequence.getActions())));
    }

    @Test
    public void prefixLongerThanSequence() {
        List<Action> prefix = new ArrayList<>(copySequence().getActions());
        prefix.add(press("V"));

        assertFalse(copySequence().startsWith(prefix));
    }

    @Test
    public void emptyPrefix() {
        assertFalse(copySequence().startsWith(new ArrayList<>()));
    }

    @Test
    public void nullPrefix() {
        assertFalse(copySequence().startsWith(null));
    }

    @Test
    public void emptySequence() {
        assertFalse(new Sequence().startsWith(List.of(press("CTRL"))));
    }
}

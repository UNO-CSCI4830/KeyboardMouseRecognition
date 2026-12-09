import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

// Tests for Action.equals()
// Two actions are the same if type and value match, timing and window don't matter
public class ActionEqualsTest {

    // same type and value
    @Test
    public void sameTypeAndValueAreEqual() {
        Action a = new Action(ActionType.KEY_PRESS, "C", 67, 0, "");
        Action b = new Action(ActionType.KEY_PRESS, "C", 67, 0, "");

        assertEquals(a, b);
    }

    // doing the same step faster or slower, or in another window, still counts
    @Test
    public void delayAndWindowAreIgnored() {
        Action fast = new Action(ActionType.KEY_PRESS, "C", 67, 10, "Book1 - Excel");
        Action slow = new Action(ActionType.KEY_PRESS, "C", 67, 900, "Book2 - Excel");

        assertEquals(fast, slow);
    }

    @Test
    public void timestampIsIgnored() {
        Action earlier = new Action(ActionType.KEY_PRESS, "C", 67, 1000L);
        Action later = new Action(ActionType.KEY_PRESS, "C", 67, 5000L);

        assertEquals(earlier, later);
    }

    // pressing C and releasing C are different actions
    @Test
    public void differentTypeIsNotEqual() {
        Action press = new Action(ActionType.KEY_PRESS, "C", 67, 0, "");
        Action release = new Action(ActionType.KEY_RELEASE, "C", 67, 0, "");

        assertNotEquals(press, release);
    }

    @Test
    public void differentValueIsNotEqual() {
        Action c = new Action(ActionType.KEY_PRESS, "C", 67, 0, "");
        Action v = new Action(ActionType.KEY_PRESS, "V", 86, 0, "");

        assertNotEquals(c, v);
    }

    // a few pixels off is still the same click
    @Test
    public void clicksCloseTogetherAreEqual() {
        Action here = new Action(ActionType.MOUSE_CLICK, "LEFT@500,300");
        Action near = new Action(ActionType.MOUSE_CLICK, "LEFT@508,294");

        assertEquals(here, near);
        assertEquals(here.hashCode(), near.hashCode());
    }

    // farther than the tolerance is a different click
    @Test
    public void clicksFarApartAreNotEqual() {
        Action here = new Action(ActionType.MOUSE_CLICK, "LEFT@500,300");
        Action there = new Action(ActionType.MOUSE_CLICK, "LEFT@511,300");

        assertNotEquals(here, there);
    }

    // same spot but a different button is a different click
    @Test
    public void clicksWithDifferentButtonsAreNotEqual() {
        Action left = new Action(ActionType.MOUSE_CLICK, "LEFT@500,300");
        Action right = new Action(ActionType.MOUSE_CLICK, "RIGHT@500,300");

        assertNotEquals(left, right);
    }

    @Test
    public void notEqualToNullOrOtherClass() {
        Action a = new Action(ActionType.KEY_PRESS, "C", 67, 0, "");

        assertFalse(a.equals(null));
        assertFalse(a.equals("KEY_PRESS(C)"));
    }

    // a equals a, and if a equals b then b equals a
    @Test
    public void reflexiveAndSymmetric() {
        Action a = new Action(ActionType.KEY_PRESS, "C", 67, 0, "");
        Action b = new Action(ActionType.KEY_PRESS, "C", 67, 250, "Notepad");

        assertTrue(a.equals(a));
        assertTrue(a.equals(b));
        assertTrue(b.equals(a));
    }

    // equal actions need the same hashCode so they work in sets and maps
    @Test
    public void equalActionsHaveSameHashCode() {
        Action a = new Action(ActionType.KEY_PRESS, "C", 67, 10, "Book1 - Excel");
        Action b = new Action(ActionType.KEY_PRESS, "C", 67, 900, "Notepad");

        assertEquals(a.hashCode(), b.hashCode());
    }
}

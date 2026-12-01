import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class WithDelayMsTest {

    @Test
    void withDelayMsReturnsUpdatedCopyWithoutChangingOriginal() {
        Action original = new Action(ActionType.KEY_PRESS, "A", 65, 123L, 15, "Editor");

        Action updated = original.withDelayMs(250);

        assertEquals(250, updated.getDelayMs());
        assertEquals(original.getType(), updated.getType());
        assertEquals(original.getValue(), updated.getValue());
        assertEquals(original.getKeyCode(), updated.getKeyCode());
        assertEquals(original.getTimestamp(), updated.getTimestamp());
        assertEquals(original.getWindowInfo(), updated.getWindowInfo());
        assertEquals(15, original.getDelayMs());
        assertThrows(IllegalArgumentException.class, () -> original.withDelayMs(-1));
    }
}

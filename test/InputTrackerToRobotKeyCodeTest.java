import java.awt.event.KeyEvent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;

// Tests for InputTracker.toRobotKeyCode()
// JNativeHook and Robot number keys differently, so this turns a recorded key into one Robot can replay
public class InputTrackerToRobotKeyCodeTest {

    @Test
    public void lettersMap() {
        assertEquals(KeyEvent.VK_A, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_A));
        assertEquals(KeyEvent.VK_C, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_C));
        assertEquals(KeyEvent.VK_Z, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_Z));
    }

    @Test
    public void numbersMap() {
        assertEquals(KeyEvent.VK_0, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_0));
        assertEquals(KeyEvent.VK_1, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_1));
        assertEquals(KeyEvent.VK_9, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_9));
    }

    @Test
    public void functionKeysMap() {
        assertEquals(KeyEvent.VK_F1, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_F1));
        assertEquals(KeyEvent.VK_F12, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_F12));
    }

    // keys whose names are different in the two libraries
    @Test
    public void keysWithDifferentNamesMap() {
        assertEquals(KeyEvent.VK_BACK_SPACE, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_BACKSPACE));
        assertEquals(KeyEvent.VK_BACK_QUOTE, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_BACKQUOTE));
        assertEquals(KeyEvent.VK_WINDOWS, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_META));
    }

    @Test
    public void modifierKeysMap() {
        assertEquals(KeyEvent.VK_SHIFT, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_SHIFT));
        assertEquals(KeyEvent.VK_CONTROL, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_CONTROL));
        assertEquals(KeyEvent.VK_ALT, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_ALT));
    }

    // right Shift used to show up as "UNKNOWN KEYCODE: 0XE36" with no Robot code
    @Test
    public void rightModifiersMapToLeftOnes() {
        assertEquals(KeyEvent.VK_SHIFT, InputTracker.toRobotKeyCode(0x0E36));
        assertEquals(KeyEvent.VK_CONTROL, InputTracker.toRobotKeyCode(0x0E1D));
        assertEquals(KeyEvent.VK_ALT, InputTracker.toRobotKeyCode(0x0E38));
        assertEquals(KeyEvent.VK_WINDOWS, InputTracker.toRobotKeyCode(0x0E5C));
    }

    @Test
    public void navigationKeysMap() {
        assertEquals(KeyEvent.VK_ENTER, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_ENTER));
        assertEquals(KeyEvent.VK_TAB, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_TAB));
        assertEquals(KeyEvent.VK_UP, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_UP));
        assertEquals(KeyEvent.VK_DELETE, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_DELETE));
    }

    // symbol keys like - = / are typed with Shift for _ + ?
    @Test
    public void symbolKeysMap() {
        assertEquals(KeyEvent.VK_MINUS, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_MINUS));
        assertEquals(KeyEvent.VK_EQUALS, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_EQUALS));
        assertEquals(KeyEvent.VK_SLASH, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_SLASH));
        assertEquals(KeyEvent.VK_SEMICOLON, InputTracker.toRobotKeyCode(NativeKeyEvent.VC_SEMICOLON));
    }

    // keys we don't know get NO_KEY_CODE instead of a wrong key
    @Test
    public void unknownKeyReturnsNoKeyCode() {
        assertEquals(Action.NO_KEY_CODE, InputTracker.toRobotKeyCode(0xFFFF));
        assertEquals(Action.NO_KEY_CODE, InputTracker.toRobotKeyCode(-5));
    }
}

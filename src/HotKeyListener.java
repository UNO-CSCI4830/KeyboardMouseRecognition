import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;
import com.github.kwhat.jnativehook.keyboard.NativeKeyListener;

public class HotKeyListener implements NativeKeyListener {

    // Include the raw right-side codes also normalized by InputTracker. Some
    // JNativeHook/platform combinations report these without VC_* field names.
    private static final Set<Integer> CTRL_CODES = withRawCodes(
            modifierCodes("CONTROL", "CTRL", "LCONTROL", "RCONTROL", "LCTRL", "RCTRL"),
            0x0E1D);
    private static final Set<Integer> SHIFT_CODES = withRawCodes(
            modifierCodes("SHIFT", "LSHIFT", "RSHIFT"), 0x0E36);
    private static final Set<Integer> ALT_CODES = withRawCodes(
            modifierCodes("ALT", "LALT", "RALT"), 0x0E38);
    private static final Set<Integer> META_CODES = withRawCodes(
            modifierCodes("META", "LMETA", "RMETA", "COMMAND", "LCOMMAND", "RCOMMAND"),
            0x0E5C);

    private static final Set<Integer> ALL_MODIFIER_CODES = combine(
            CTRL_CODES, SHIFT_CODES, ALT_CODES, META_CODES);

    private final Set<Integer> keysHeld = new HashSet<>();
    private final HotKeyState hotkeyState;

    public HotKeyListener(HotKeyState hotkeyState) {
        if (hotkeyState == null) {
            throw new IllegalArgumentException("HotKeyState cannot be null");
        }
        this.hotkeyState = hotkeyState;
    }

    @Override
    public void nativeKeyPressed(NativeKeyEvent e) {

        int code = e.getKeyCode();
        boolean ctrl;
        boolean shift;
        boolean alt;
        boolean meta;

        synchronized (keysHeld) {
            // Ignore auto-repeat events until the key is released.
            if (!keysHeld.add(code) || ALL_MODIFIER_CODES.contains(code)) {
                return;
            }

            ctrl = containsAny(keysHeld, CTRL_CODES);
            shift = containsAny(keysHeld, SHIFT_CODES);
            alt = containsAny(keysHeld, ALT_CODES);
            meta = containsAny(keysHeld, META_CODES);
        }

        if (hotkeyState.handleKeyPressed(code, ctrl, shift, alt, meta)) {
            System.out.println("[HotKeyListener] hotkey matched: "
                    + (ctrl ? "CTRL " : "")
                    + (shift ? "SHIFT " : "")
                    + (alt ? "ALT " : "")
                    + (meta ? "META " : "")
                    + NativeKeyEvent.getKeyText(code));
        }
    }

    @Override
    public void nativeKeyReleased(NativeKeyEvent e) {
        synchronized (keysHeld) {
            keysHeld.remove(e.getKeyCode());
        }
    }

    private static boolean containsAny(Set<Integer> held, Set<Integer> candidates) {
        for (Integer candidate : candidates) {
            if (held.contains(candidate)) {
                return true;
            }
        }
        return false;
    }

    private static Set<Integer> withRawCodes(Set<Integer> existing, int... rawCodes) {
        Set<Integer> codes = new HashSet<>(existing);
        for (int code : rawCodes) {
            codes.add(code);
        }
        return Collections.unmodifiableSet(codes);
    }

    private static Set<Integer> modifierCodes(String... names) {
        Set<Integer> codes = new HashSet<>();

        for (String name : names) {
            try {
                Field field = NativeKeyEvent.class.getField("VC_" + name);
                if (Modifier.isStatic(field.getModifiers()) && field.getType() == int.class) {
                    codes.add(field.getInt(null));
                }
            } catch (ReflectiveOperationException ignored) {
                // Some platforms/JNativeHook versions expose fewer modifier aliases.
            }
        }

        return Collections.unmodifiableSet(codes);
    }

    @SafeVarargs
    private static Set<Integer> combine(Set<Integer>... sets) {
        Set<Integer> combined = new HashSet<>();
        for (Set<Integer> set : sets) {
            combined.addAll(set);
        }
        return Collections.unmodifiableSet(combined);
    }
}

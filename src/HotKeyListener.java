import java.util.HashSet;
import java.util.Set;

import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;
import com.github.kwhat.jnativehook.keyboard.NativeKeyListener;

public class HotKeyListener implements NativeKeyListener {

    private final Set<Integer> keysHeld = new HashSet<>();
    private final HotKeyState hotkeyState;

    public HotKeyListener(HotKeyState hotkeyState) {
        this.hotkeyState = hotkeyState;
    }

    @Override
    public void nativeKeyPressed(NativeKeyEvent e) {

        int code = e.getKeyCode();
        keysHeld.add(code);

        boolean ctrl =
            keysHeld.contains(NativeKeyEvent.VC_CONTROL);

        boolean shift =
            keysHeld.contains(NativeKeyEvent.VC_SHIFT);

        if (!ctrl || !shift) {
            return;
        }

        if (code == NativeKeyEvent.VC_BACKQUOTE) {
            hotkeyState.requestStopReplay();
        }

        if (code == NativeKeyEvent.VC_A) {
            hotkeyState.requestApprovePopup();
        }

        if (code == NativeKeyEvent.VC_D) {
            hotkeyState.requestDismissPopup();
        }
    }

    @Override
    public void nativeKeyReleased(NativeKeyEvent e) {
        keysHeld.remove(e.getKeyCode());
    }
}

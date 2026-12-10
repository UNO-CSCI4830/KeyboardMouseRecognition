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

        if (!ctrl) {
            return;
        }

        System.out.println("[HotKeyListener] ctrl=true, shift=" + shift + ", code=" + code
            + " (VC_" + NativeKeyEvent.getKeyText(code) + ")");

        if (code == NativeKeyEvent.VC_BACKQUOTE) {
            System.out.println("[HotKeyListener] → STOP REPLAY hotkey fired!");
            hotkeyState.requestStopReplay();
        }

        if (code == NativeKeyEvent.VC_A) {
            System.out.println("[HotKeyListener] → APPROVE POPUP hotkey fired!");
            hotkeyState.requestApprovePopup();
        }

        if (code == NativeKeyEvent.VC_D) {
            System.out.println("[HotKeyListener] → DISMISS POPUP hotkey fired!");
            hotkeyState.requestDismissPopup();
        }
    }

    @Override
    public void nativeKeyReleased(NativeKeyEvent e) {
        keysHeld.remove(e.getKeyCode());
    }
}

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;

/**
 * Shared hotkey configuration and dispatch state.
 * examples: "CTRL A", "CTRL SHIFT A", "CTRL+SHIFT+A"
 */
public class HotKeyState {

    private final AtomicBoolean stopReplayRequested = new AtomicBoolean(false);
    private final AtomicBoolean approvePopupRequested = new AtomicBoolean(false);
    private final AtomicBoolean dismissPopupRequested = new AtomicBoolean(false);

    private volatile String stopReplay = "";
    private volatile String approvePopup = "";
    private volatile String dismissPopup = "";

    private volatile HotKeyBinding stopReplayBinding;
    private volatile HotKeyBinding approvePopupBinding;
    private volatile HotKeyBinding dismissPopupBinding;

    /*
     * A popup registration stack is used because more than one popup may be
     * in a queue and it breaks stuff otherwise
     */
    private final Object popupHandlerLock = new Object();
    private final Map<Long, PopupHotkeyHandler> popupHandlers = new LinkedHashMap<>();
    private long nextPopupHandlerId = 1L;

    public interface PopupHotkeyHandler {
        void approve();
        void dismiss();
    }

    // --- getters / setters for config ---

    public String getStopReplay() {
        return stopReplay;
    }

    public void setStopReplay(String binding) {
        HotKeyBinding parsed = HotKeyBinding.parse(binding);
        stopReplayBinding = parsed;
        stopReplay = binding.trim();
    }

    public String getApprovePopup() {
        return approvePopup;
    }

    public void setApprovePopup(String binding) {
        HotKeyBinding parsed = HotKeyBinding.parse(binding);
        approvePopupBinding = parsed;
        approvePopup = binding.trim();
    }

    public String getDismissPopup() {
        return dismissPopup;
    }

    public void setDismissPopup(String binding) {
        HotKeyBinding parsed = HotKeyBinding.parse(binding);
        dismissPopupBinding = parsed;
        dismissPopup = binding.trim();
    }

    // null if valid
    public static String validate(String binding) {
        try {
            HotKeyBinding.parse(binding);
            return null;
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
    }

    public boolean handleKeyPressed(
            int keyCode,
            boolean ctrl,
            boolean shift,
            boolean alt,
            boolean meta) {

        boolean matched = false;

        HotKeyBinding stop = stopReplayBinding;
        if (stop != null && stop.matches(keyCode, ctrl, shift, alt, meta)) {
            requestStopReplay();
            matched = true;
        }

        HotKeyBinding approve = approvePopupBinding;
        if (approve != null && approve.matches(keyCode, ctrl, shift, alt, meta)) {
            requestApprovePopup();
            matched = true;
        }

        HotKeyBinding dismiss = dismissPopupBinding;
        if (dismiss != null && dismiss.matches(keyCode, ctrl, shift, alt, meta)) {
            requestDismissPopup();
            matched = true;
        }

        return matched;
    }

    public void requestStopReplay() {
        stopReplayRequested.set(true);
    }

    public void requestApprovePopup() {
        dispatchPopupAction(true);
    }

    public void requestDismissPopup() {
        dispatchPopupAction(false);
    }

    private void dispatchPopupAction(boolean approve) {
        synchronized (popupHandlerLock) {
            PopupHotkeyHandler active = null;
            for (PopupHotkeyHandler handler : popupHandlers.values()) {
                active = handler;
            }

            if (active == null) {
                // Retain the pending-flag behavior for callers that still poll it.
                (approve ? approvePopupRequested : dismissPopupRequested).set(true);
                return;
            }

            // The NotifPopup handler only posts Swing work onto the EDT.
            if (approve) {
                active.approve();
            } else {
                active.dismiss();
            }
        }
    }

    /**
     * Registers the popup that should receive approve/dismiss hotkeys.
     * Registrations are removed in show()'s finally block.
     */
    public long registerPopupHandler(PopupHotkeyHandler handler) {
        if (handler == null) {
            throw new IllegalArgumentException("Popup hotkey handler cannot be null");
        }

        synchronized (popupHandlerLock) {
            long id = nextPopupHandlerId++;
            popupHandlers.put(id, handler);
            return id;
        }
    }

    public void unregisterPopupHandler(long registrationId) {
        synchronized (popupHandlerLock) {
            popupHandlers.remove(registrationId);
        }
    }

    public boolean consumeStopReplay() {
        return stopReplayRequested.getAndSet(false);
    }

    public boolean consumeApprovePopup() {
        return approvePopupRequested.getAndSet(false);
    }

    public boolean consumeDismissPopup() {
        return dismissPopupRequested.getAndSet(false);
    }

    // --- HotKeyConfiguration accessor (for Config.java) ---

    public HotKeyConfiguration getConfig() {
        return new HotKeyConfiguration(stopReplay, approvePopup, dismissPopup);
    }

    // --- Simple data holder used by Config ---
    public static class HotKeyConfiguration {
        private final String stopReplay;
        private final String approvePopup;
        private final String dismissPopup;

        public HotKeyConfiguration(String stopReplay, String approvePopup, String dismissPopup) {
            this.stopReplay = stopReplay;
            this.approvePopup = approvePopup;
            this.dismissPopup = dismissPopup;
        }

        public String getStopReplay() {
            return stopReplay;
        }

        public String getApprovePopup() {
            return approvePopup;
        }

        public String getDismissPopup() {
            return dismissPopup;
        }
    }

    private static final class HotKeyBinding {
        private final int keyCode;
        private final boolean ctrl;
        private final boolean shift;
        private final boolean alt;
        private final boolean meta;

        private HotKeyBinding(
                int keyCode,
                boolean ctrl,
                boolean shift,
                boolean alt,
                boolean meta) {
            this.keyCode = keyCode;
            this.ctrl = ctrl;
            this.shift = shift;
            this.alt = alt;
            this.meta = meta;
        }

        private static HotKeyBinding parse(String rawBinding) {
            if (rawBinding == null || rawBinding.trim().isEmpty()) {
                throw new IllegalArgumentException("Hotkey binding cannot be blank");
            }

            String[] tokens = rawBinding.trim().toUpperCase(Locale.ROOT).split("[+\\s]+");
            boolean ctrl = false;
            boolean shift = false;
            boolean alt = false;
            boolean meta = false;
            String keyToken = null;

            for (String rawToken : tokens) {
                if (rawToken.isEmpty()) {
                    continue;
                }

                String token = rawToken.startsWith("VC_")
                        ? rawToken.substring(3)
                        : rawToken;

                switch (token) {
                    case "CTRL":
                    case "CONTROL":
                        ctrl = true;
                        break;
                    case "SHIFT":
                        shift = true;
                        break;
                    case "ALT":
                        alt = true;
                        break;
                    case "META":
                    case "CMD":
                    case "COMMAND":
                    case "WIN":
                    case "WINDOWS":
                        meta = true;
                        break;
                    default:
                        if (keyToken != null) {
                            throw new IllegalArgumentException(
                                    "Hotkey must contain exactly one non-modifier key: " + rawBinding);
                        }
                        keyToken = normalizeKeyToken(token);
                        break;
                }
            }

            if (keyToken == null) {
                throw new IllegalArgumentException("Hotkey is missing its non-modifier key: " + rawBinding);
            }

            return new HotKeyBinding(resolveKeyCode(keyToken), ctrl, shift, alt, meta);
        }

        private boolean matches(
                int pressedKeyCode,
                boolean actualCtrl,
                boolean actualShift,
                boolean actualAlt,
                boolean actualMeta) {
            return keyCode == pressedKeyCode
                    && ctrl == actualCtrl
                    && shift == actualShift
                    && alt == actualAlt
                    && meta == actualMeta;
        }

        private static String normalizeKeyToken(String token) {
            switch (token) {
                case "BACKTICK":
                case "GRAVE":
                case "`":
                    return "BACKQUOTE";
                case "ESC":
                    return "ESCAPE";
                case "PGUP":
                    return "PAGE_UP";
                case "PGDN":
                    return "PAGE_DOWN";
                case "DEL":
                    return "DELETE";
                case "INS":
                    return "INSERT";
                default:
                    return token;
            }
        }

        private static int resolveKeyCode(String token) {
            String fieldName = "VC_" + token;
            try {
                Field field = NativeKeyEvent.class.getField(fieldName);
                if (!Modifier.isStatic(field.getModifiers()) || field.getType() != int.class) {
                    throw new IllegalArgumentException("Not a JNativeHook key code: " + token);
                }
                return field.getInt(null);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalArgumentException(
                        "Unknown JNativeHook key name '" + token
                                + "'. Use a NativeKeyEvent VC_* key name.",
                        ex);
            }
        }
    }
}

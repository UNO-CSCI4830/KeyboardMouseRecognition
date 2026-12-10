import java.util.concurrent.atomic.AtomicBoolean;

public class HotKeyState {

    private AtomicBoolean stopReplayRequested = new AtomicBoolean(false);
    private AtomicBoolean approvePopupRequested = new AtomicBoolean(false);
    private AtomicBoolean dismissPopupRequested = new AtomicBoolean(false);
    private String stopReplay = "CTRL BACKQUOTE";
    private String approvePopup = "CTRL A";
    private String dismissPopup = "CTRL D";

    // --- getters / setters for config ---
    public String getStopReplay()   { return stopReplay; }
    public void setStopReplay(String s) { this.stopReplay = s; }
    public String getApprovePopup() { return approvePopup; }
    public void setApprovePopup(String s) { this.approvePopup = s; }
    public String getDismissPopup() { return dismissPopup; }
    public void setDismissPopup(String s) { this.dismissPopup = s; }

    public void requestStopReplay() {
        stopReplayRequested.set(true);
    }

    public void requestApprovePopup() {
        approvePopupRequested.set(true);
    }

    public void requestDismissPopup() {
        dismissPopupRequested.set(true);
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

        public String getStopReplay()    { return stopReplay; }
        public String getApprovePopup()  { return approvePopup; }
        public String getDismissPopup()  { return dismissPopup; }
    }
}

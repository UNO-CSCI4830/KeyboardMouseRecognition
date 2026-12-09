public class HotKeyState {

    private volatile boolean stopReplayRequested;
    private volatile boolean approvePopupRequested;
    private volatile boolean dismissPopupRequested;

    public void requestStopReplay() {
        stopReplayRequested = true;
    }

    public void requestApprovePopup() {
        approvePopupRequested = true;
    }

    public void requestDismissPopup() {
        dismissPopupRequested = true;
    }

    public boolean consumeStopReplay() {
        boolean value = stopReplayRequested;
        stopReplayRequested = false;
        return value;
    }

    public boolean consumeApprovePopup() {
        boolean value = approvePopupRequested;
        approvePopupRequested = false;
        return value;
    }

    public boolean consumeDismissPopup() {
        boolean value = dismissPopupRequested;
        dismissPopupRequested = false;
        return value;
    }
}

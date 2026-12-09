import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NotifPopupTest {

    // Must match labels in NotifPopup.show()
    private static final String AUTOMATE_LABEL = "Automate!";
    private static final String DISMISS_LABEL = "Nope!";

    // Make an InputTracker fro testing
    private static class RecordingTracker extends InputTracker {
        final List<Boolean> pauseCalls = new ArrayList<>();

        @Override
        public void setPaused(boolean paused) {
            pauseCalls.add(paused);
            super.setPaused(paused);
        }
    }
    private static class hotKeyState extends HotKeyState {
       
    }
    private RecordingTracker tracker;
    private hotKeyState hotkeystate; 
    private NotifPopup popup;

    @BeforeEach
    void setUp() {
        tracker = new RecordingTracker();
        hotkeystate = new hotKeyState(); 
        popup = new NotifPopup(tracker, hotkeystate);
    }

    @AfterEach
    void tearDown() {
        // Close all popups that may have been created
        for (Window window : Window.getWindows()) {
            window.dispose();
        }
    }

    //getTimeoutMs
    @Test
    void getTimeoutMs_returnsDefaultOnNewPopup() {
        assertEquals(NotifPopup.DEFAULT_TIMEOUT_MS, popup.getTimeoutMs());
    }


    //setTimeoutMs
    @Test
    void setTimeoutMs_updatesTimeout() {
        popup.setTimeoutMs(42069);

        assertEquals(42069, popup.getTimeoutMs());
    }

    @Test
    void setTimeoutMs_zeroThrows() {
        assertThrows(IllegalArgumentException.class, () -> popup.setTimeoutMs(0));
    }

    @Test
    void setTimeoutMs_negativeThrows() {
        assertThrows(IllegalArgumentException.class, () -> popup.setTimeoutMs(-1));
    }

    @Test
    void setTimeoutMs_rejectedValueKeepsPreviousTimeout() {
        popup.setTimeoutMs(6767);

        assertThrows(IllegalArgumentException.class, () -> popup.setTimeoutMs(-1));

        assertEquals(6767, popup.getTimeoutMs());
    }


    //show (needs display to not explode)
    @Test
    void show_returnsTrueWhenAutomateClicked() {
        assumeDisplay();
        popup.setTimeoutMs(5_001); //initialize anyway
        clickButtonWhenShown(AUTOMATE_LABEL);

        assertTrue(popup.show(sampleSequence()));
    }

    @Test
    void show_returnsFalseWhenDismissClicked() {
        assumeDisplay();
        popup.setTimeoutMs(5_001);
        clickButtonWhenShown(DISMISS_LABEL);

        assertFalse(popup.show(sampleSequence()));
    }

    @Test
    void show_returnsFalseWhenTimedOut() {
        assumeDisplay();
        popup.setTimeoutMs(203); // no clicks, timeout test

        assertFalse(popup.show(sampleSequence()));
    }

    @Test
    void show_doesNotTouchInputTrackerPause() {
        assumeDisplay();
        popup.setTimeoutMs(203);

        popup.show(sampleSequence());

        // ensure old pause() call logic DOESN'T happen
        assertEquals(List.of(), tracker.pauseCalls);
    }


    //helper Functions
    private static void assumeDisplay() {
        assumeFalse(GraphicsEnvironment.isHeadless(), "show() needs a display");
    }

    private static Sequence sampleSequence() {
        Sequence sequence = new Sequence();
        sequence.addAction(new Action(ActionType.KEY_PRESS, "CTRL", Action.NO_KEY_CODE, 0, ""));
        sequence.addAction(new Action(ActionType.KEY_PRESS, "C", Action.NO_KEY_CODE, 0, ""));
        return sequence;
    }


    // 5s wait for the popup to appear on screen, then clicks the button with label variables
    private static void clickButtonWhenShown(String label) {
        Thread clicker = new Thread(() -> {
            long deadline = System.currentTimeMillis() + 5_000;
            while (System.currentTimeMillis() < deadline) {
                for (Window window : Window.getWindows()) {
                    if (window.isShowing()) {
                        JButton button = findButton(window, label);
                        if (button != null) {
                            SwingUtilities.invokeLater(button::doClick);
                            return;
                        }
                    }
                }
                try {
                    Thread.sleep(20);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });
        clicker.setDaemon(true);
        clicker.start();
    }

    private static JButton findButton(Container parent, String label) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JButton && label.equals(((JButton) child).getText())) {
                return (JButton) child;
            }
            if (child instanceof Container) {
                JButton found = findButton((Container) child, label);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
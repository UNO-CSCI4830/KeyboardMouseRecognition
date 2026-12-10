//I do not miss writing Java code...
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Rectangle;
import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;

public class NotifPopup {

    // Ignoring after 15(default) seconds == cancel.
    public static final int DEFAULT_TIMEOUT_MS = 15_000;
    private static final int MARGIN = 16; //play with this value to adjust screen safe are
    private volatile int timeoutMs  = DEFAULT_TIMEOUT_MS; // changeable timeout setting
    private final HotKeyState hotkeyState;

    public int getTimeoutMs() {
        return timeoutMs;
    }
    public void setTimeoutMs(int timeout) {
        if (timeout <= 0) {
            throw new IllegalArgumentException("Timeout must be positive");
        }
        this.timeoutMs = timeout;
    }
    private final InputTracker inputTracker;

    public NotifPopup(InputTracker inputTracker, HotKeyState hotkeyState) {
        String LAF;
        this.inputTracker = inputTracker;
        this.hotkeyState = hotkeyState; 
        if (System.getProperty("os.name", "").toLowerCase().contains("linux")) {
            // GTK set explicitly on Linux [i love you archwiki]
            LAF = "com.sun.java.swing.plaf.gtk.GTKLookAndFeel";
        } else {
            // native LAF on [everywhere else (win32)]
            LAF = UIManager.getSystemLookAndFeelClassName();
        }
        try {
            UIManager.setLookAndFeel(LAF);
        } catch (Exception ignored) {}
    } //UI styling

    // Console log ms
    private static void log(long start, String message) {
        System.out.println("[NotifPopup +" + (System.currentTimeMillis() - start) + "ms] " + message);
    }

    // Build a JButton with icon + hotkey label
    private static javax.swing.JButton makeButton(String text, ImageIcon icon, String hotkeyLabel) {
        javax.swing.JButton button = new javax.swing.JButton();
        if (icon != null) {
            // Scale icon to ~32px height for better visibility
            Image img = icon.getImage();
            int newHeight = 32;
            int newWidth = (int) (img.getWidth(null) * (newHeight / (double) img.getHeight(null)));
            ImageIcon scaled = new ImageIcon(img.getScaledInstance(newWidth, newHeight, Image.SCALE_SMOOTH));
            button.setIcon(scaled);
        }
        button.setText(text + " (" + hotkeyLabel + ")");
        return button;
    }

    // Approval notification
    // Return T/F based on user choice
    public boolean show(Sequence match) {
        //initialize logging variables
        final long start = System.currentTimeMillis();
        final boolean[] timedOut = { false }; //if we hit timeoutMs
        final boolean[] closed   = { false }; //guard against double-dispose

        log(start, "show() called, sequence has " + match.size() + " actions");

        // Icons: checkmark and big ol X (std Swing resources)
        ImageIcon checkIcon = loadIcon("/javax/swing/resources/check.gif");
        ImageIcon xIcon = loadIcon("/javax/swing/resources/x.gif");

// Buttons with icons + hotkey labels
        String approveHotkey = hotkeyState.getApprovePopup();
        String dismissHotkey = hotkeyState.getDismissPopup();

        javax.swing.JButton btnApprove = makeButton("Automate!", checkIcon, approveHotkey);
        javax.swing.JButton btnDeny = makeButton("Nope!", xIcon, dismissHotkey);

        // One action per line; scrolls if sequence is longer than 10 actions.
        StringBuilder lines = new StringBuilder();
        for (Action action : match.getActions()) {
            lines.append(action.toStringPretty()).append('\n');
        }
        JTextArea actionList = new JTextArea(lines.toString(), Math.min(match.size(), 10), 30);
        actionList.setEditable(false);

        Object message = new Object[] {
                "Automate these " +match.size()+ " actions? \uD83E\uDD7A",
                new JScrollPane(actionList)
        };
        JOptionPane pane = new JOptionPane(
                message, JOptionPane.QUESTION_MESSAGE, JOptionPane.DEFAULT_OPTION, null,
                new Object[] { btnApprove, btnDeny }, btnApprove);
        try {
            SwingUtilities.invokeAndWait(() -> {
                log(start, "on Swing thread, creating dialog");
                JDialog dialog = pane.createDialog("Automation Assistant");
                log(start, "dialog created");
                dialog.setAlwaysOnTop(true);
                dialog.setFocusableWindowState(false); // never steal keyboard focus

                // Bottom-right corner, above the taskbar.
                Rectangle area = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
                dialog.setLocation(area.x + area.width - dialog.getWidth() - MARGIN,
                        area.y + area.height - dialog.getHeight() - MARGIN);

                // Wire button clicks to actually close the dialog
                btnApprove.addActionListener(e -> {
                    pane.setValue(btnApprove);
                    dialog.dispose();
                });
                btnDeny.addActionListener(e -> {
                    pane.setValue(btnDeny);
                    dialog.dispose();
                });

                // Timeout timer, the timer for timeouts,timeout's timer, the timer specifically for timeouts
                Timer timeout = new Timer(timeoutMs, e -> {
                    if (!closed[0]) {
                        timedOut[0] = true;
                        dialog.dispose();
                    }
                });
                timeout.setRepeats(false);
                timeout.start();
                log(start, "showing dialog (timeout " + timeoutMs + "ms)");

                // Hotkey polling timer
                Timer hotkeyTimer = new Timer(50, e -> {

                    boolean approved = hotkeyState.consumeApprovePopup();
                    boolean dismissed = hotkeyState.consumeDismissPopup();

                    if (approved) {
                        log(start, "HOTKEY APPROVE consumed → closing dialog");
                        pane.setValue(btnApprove);
                        dialog.dispose();
                    }
                    if (dismissed) {
                        log(start, "HOTKEY DISMISS consumed → closing dialog");
                        pane.setValue(btnDeny);
                        dialog.dispose();
                    }

                });

                hotkeyTimer.start();
                dialog.setVisible(true); // modal: blocks until a button, the X, or the timeout

                hotkeyTimer.stop();
                hotkeyState.consumeApprovePopup();
                hotkeyState.consumeDismissPopup();
                timeout.stop();
                closed[0] = true;
                log(start, "dialog closed");
            });
        } catch (Exception e) {
            log(start, "error showing popup: " + e);
            e.printStackTrace();
        }
        //return code with logging
        Object value = pane.getValue();
        boolean approved = btnApprove.equals(value);
        String outcome = approved ? "approved"
                : timedOut[0] ? "timed out (counted as dismissed)"
                : btnDeny.equals(value) ? "dismissed"
                : "closed without choosing (counted as dismissed)";
        log(start, "result: " + outcome);
        return approved;
    }
    private static ImageIcon loadIcon(String path) {
        var url = NotifPopup.class.getResource(path);
        return url != null ? new ImageIcon(url) : null;
    }

}

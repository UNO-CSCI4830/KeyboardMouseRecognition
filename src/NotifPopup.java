//I do not miss writing Java code...
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Rectangle;
import java.lang.reflect.InvocationTargetException;
import java.awt.image.BufferedImage;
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
    private final InputTracker inputTracker;

    public int getTimeoutMs() {
        return timeoutMs;
    }

    public void setTimeoutMs(int timeout) {
        if (timeout <= 0) {
            throw new IllegalArgumentException("Timeout must be positive");
        }
        this.timeoutMs = timeout;
    }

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

        if (icon != null && icon.getImage() != null) {
            Image image = icon.getImage();
            int originalHeight = image.getHeight(null);
            int originalWidth = image.getWidth(null);

            if (originalHeight > 0 && originalWidth > 0) {
                int newHeight = 32;
                int newWidth = Math.max(1,
                        (int) (originalWidth * (newHeight / (double) originalHeight)));
                Image scaledImage = image.getScaledInstance(
                        newWidth, newHeight, Image.SCALE_SMOOTH);
                button.setIcon(new ImageIcon(scaledImage));
            }
        }
        button.setText(text + " (" + hotkeyLabel + ")");
        return button;
    }

    // Approval notification
    // Return T/F based on user choice
    public boolean show(Sequence match) {
        //initialize logging variables
        final long start = System.currentTimeMillis();
        final boolean[] approvedResult = { false };

        Runnable showTask = () -> {
            final boolean[] timedOut = { false };
            final boolean[] closed = { false };

            log(start, "on Swing thread, creating dialog for "
                    + match.size() + " actions");
        // Icons: checkmark and cancel from a gtk theme i had lying around
            ImageIcon checkIcon = loadIcon("/dialog-apply.png");
            ImageIcon xIcon = loadIcon("/dialog-cancel.png");

            String approveHotkey = hotkeyState.getApprovePopup();
            String dismissHotkey = hotkeyState.getDismissPopup();

            javax.swing.JButton btnApprove =
                    makeButton("Automate!", checkIcon, approveHotkey);
            javax.swing.JButton btnDeny =
                    makeButton("Nope!", xIcon, dismissHotkey);

            StringBuilder lines = new StringBuilder();
            for (Action action : match.getActions()) {
                lines.append(action.toStringPretty()).append('\n');
            }

            JTextArea actionList =
                    new JTextArea(lines.toString(), Math.min(match.size(), 10), 30);
            actionList.setEditable(false);

            Object message = new Object[] {
                    "Automate these " + match.size() + " actions? \uD83E\uDD7A",
                    new JScrollPane(actionList)
            };

            JOptionPane pane = new JOptionPane(
                    message,
                    JOptionPane.QUESTION_MESSAGE,
                    JOptionPane.DEFAULT_OPTION,
                    null,
                    new Object[] { btnApprove, btnDeny },
                    btnApprove);

            JDialog dialog = pane.createDialog("Automation Assistant");
            dialog.setAlwaysOnTop(true);

            // Keep the popup from taking focus; JNativeHook receives global keys
            // independently of Swing focus.
            dialog.setFocusableWindowState(false);

            Rectangle area =
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            dialog.setLocation(
                    area.x + area.width - dialog.getWidth() - MARGIN,
                    area.y + area.height - dialog.getHeight() - MARGIN);

            btnApprove.addActionListener(e -> {
                pane.setValue(btnApprove);
                dialog.dispose();
            });

            btnDeny.addActionListener(e -> {
                pane.setValue(btnDeny);
                dialog.dispose();
            });

            Timer timeout = new Timer(timeoutMs, e -> {
                if (!closed[0] && dialog.isDisplayable()) {
                    timedOut[0] = true;
                    dialog.dispose();
                }
            });
            timeout.setRepeats(false);


            long popupRegistration = hotkeyState.registerPopupHandler(
                    new HotKeyState.PopupHotkeyHandler() {
                        @Override
                        public void approve() {
                            SwingUtilities.invokeLater(() -> {
                                if (!closed[0] && dialog.isShowing()) {
                                    log(start, "HOTKEY APPROVE received");
                                    pane.setValue(btnApprove);
                                    dialog.dispose();
                                }
                            });
                        }

                        @Override
                        public void dismiss() {
                            SwingUtilities.invokeLater(() -> {
                                if (!closed[0] && dialog.isShowing()) {
                                    log(start, "HOTKEY DISMISS received");
                                    pane.setValue(btnDeny);
                                    dialog.dispose();
                                }
                            });
                        }
                    });

            try {
                timeout.start();
                log(start, "showing dialog (timeout " + timeoutMs + "ms)");

                // Preserve requests made programmatically before dialog opened
                boolean pendingApprove = hotkeyState.consumeApprovePopup();
                boolean pendingDismiss = hotkeyState.consumeDismissPopup();

                if (pendingApprove || pendingDismiss) {
                    if (pendingApprove) {
                        pane.setValue(btnApprove);
                    }
                    if (pendingDismiss) {
                        // If both were pending, dismissal wins, as in the old timer.
                        pane.setValue(btnDeny);
                    }
                    dialog.dispose();
                } else {
                    dialog.setVisible(true); // modal; Swing runs a nested event loop
                }
            } finally {
                closed[0] = true;
                timeout.stop();
                hotkeyState.unregisterPopupHandler(popupRegistration);
                if (dialog.isDisplayable()) {
                    dialog.dispose();
                }
                log(start, "dialog closed");
            }

            Object value = pane.getValue();
            approvedResult[0] = btnApprove.equals(value);

            String outcome = approvedResult[0] ? "approved"
                    : timedOut[0] ? "timed out (counted as dismissed)"
                    : btnDeny.equals(value) ? "dismissed"
                    : "closed without choosing (counted as dismissed)";
            log(start, "result: " + outcome);
        };

        try {
            if (SwingUtilities.isEventDispatchThread()) {
                showTask.run();
            } else {
                SwingUtilities.invokeAndWait(showTask);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log(start, "interrupted while showing popup");
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            log(start, "error showing popup: " + cause);
            cause.printStackTrace();
        }

        return approvedResult[0];
    }
    private static ImageIcon loadIcon(String path) {
        java.net.URL url = NotifPopup.class.getResource(path);
        return url != null ? new ImageIcon(url) : null;
    }

}

import java.util.Arrays;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;

public class PasswordPopup {

    private PasswordPopup() {
        // Utility class.
    }

    // Returns the typed password (cancel == null)
    public static char[] askPassword(String message) {
        while (true) {
            JPasswordField field = createPasswordField();
            int result = JOptionPane.showConfirmDialog(
                    null,
                    new Object[] { message, field },
                    "Automation Assistant — Database Password",
                    JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE);

            if (result != JOptionPane.OK_OPTION) {
                field.setText("");
                return null;
            }

            char[] password = field.getPassword();
            field.setText("");
            if (password.length > 0) {
                return password;
            }

            Arrays.fill(password, '\0');
            JOptionPane.showMessageDialog(
                    null,
                    "The database password cannot be empty.",
                    "Password required",
                    JOptionPane.WARNING_MESSAGE);
        }
    }

    //test twice for typos/keybord polling errors
    public static char[] askNewPassword(String message) {
        while (true) {
            char[] password = askPassword(message);
            if (password == null) {
                return null;
            }

            char[] confirmation = askPassword("Confirm the new database password:");
            if (confirmation == null) {
                Arrays.fill(password, '\0');
                return null;
            }

            boolean matches = Arrays.equals(password, confirmation);
            Arrays.fill(confirmation, '\0');
            if (matches) {
                return password;
            }

            Arrays.fill(password, '\0');
            JOptionPane.showMessageDialog(
                    null,
                    "The passwords did not match. Please try again.",
                    "Password mismatch",
                    JOptionPane.WARNING_MESSAGE);
        }
    }

    //wrapper for String methods
    public static String ask(String message) {
        char[] password = askPassword(message);
        if (password == null) {
            return null;
        }
        try {
            return new String(password);
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private static JPasswordField createPasswordField() {
        JPasswordField field = new JPasswordField(40);
        // Focus Password field
        field.addAncestorListener(new AncestorListener() {
            @Override
            public void ancestorAdded(AncestorEvent event) {
                field.requestFocusInWindow();
            }

            @Override
            public void ancestorRemoved(AncestorEvent event) {
                // No action required.
            }

            @Override
            public void ancestorMoved(AncestorEvent event) {
                // No action required.
            }
        });
        return field;
    }
}

import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.event.AncestorEvent;
import javax.swing.event.AncestorListener;

public class PasswordPopup {

    // Returns the typed password (cancel == null)
    public static String ask(String message) {
        JPasswordField field = new JPasswordField(40);
        // Focus Password field
        field.addAncestorListener(new AncestorListener() {
            public void ancestorAdded(AncestorEvent e) { field.requestFocusInWindow(); }
            public void ancestorRemoved(AncestorEvent e) {}
            public void ancestorMoved(AncestorEvent e) {}
        });
        int result = JOptionPane.showConfirmDialog(null, new Object[] { message, field },
                "Automation Assistant", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        return (result == JOptionPane.OK_OPTION) ? new String(field.getPassword()) : null;
    }
}
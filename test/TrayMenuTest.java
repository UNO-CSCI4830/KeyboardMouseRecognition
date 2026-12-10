import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.MenuItem;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class TrayMenuTest {

    // Counts show() calls instead of opening a window.
    // Its constructor still starts the JavaFX toolkit, so these tests need a display.
    private static class RecordingSettingsPage extends SettingsPage {
        int showCalls = 0;

        RecordingSettingsPage() {
            super(null, null, null, null, null); // the popup and tracker aren't used by these tests
        }

        @Override
        public void show() {
            showCalls++;
        }
    }

    private RecordingSettingsPage settingsPage;
    private TrayIcon installed;

    @BeforeEach
    void setUp() {
        settingsPage = null;
        installed = null;
    }

    @AfterEach
    void tearDown() {
        if (installed != null) {
            SystemTray.getSystemTray().remove(installed);
        }
    }

    @Test
    void install_doesNotThrowWhenTrayUnsupported() {
        assumeFalse(SystemTray.isSupported(), "only runs where there is no system tray");

        assertDoesNotThrow(() -> new TrayMenu(null, null).install());
    }

    @Test
    void install_addsTrayIcon() {
        assertNotNull(installAndGetIcon());
    }

    @Test
    void settingsMenuItem_opensSettingsPage() {
        TrayIcon trayIcon = installAndGetIcon();
        assertNotNull(trayIcon);
        MenuItem settingsItem = trayIcon.getPopupMenu().getItem(0);

        fire(settingsItem, settingsItem.getActionListeners());

        assertEquals(1, settingsPage.showCalls);
    }

    @Test
    void trayIconDoubleClick_opensSettingsPage() {
        TrayIcon icon = installAndGetIcon();

        assertNotNull(icon);
        fire(icon, icon.getActionListeners());

        assertEquals(1, settingsPage.showCalls);
    }

    // "Stop Program" just exit(0)s which would kill JUnit

    // Installs the tray icon and returns it (or null if system tray isn't available)
    private TrayIcon installAndGetIcon() {
        assumeTrue(SystemTray.isSupported(), "needs a system tray");
        settingsPage = new RecordingSettingsPage();
        int before = SystemTray.getSystemTray().getTrayIcons().length;

        new TrayMenu(settingsPage, null).install();

        TrayIcon[] icons = SystemTray.getSystemTray().getTrayIcons();
        if (icons.length == before) {
            return null;
        }
        installed = icons[icons.length - 1];
        return installed;
    }

    // Calls the listeners directly instead of clicks
    private static void fire(Object source, ActionListener[] listeners) {
        ActionEvent event = new ActionEvent(source, ActionEvent.ACTION_PERFORMED, "");
        for (ActionListener listener : listeners) {
            listener.actionPerformed(event);
        }
    }
}

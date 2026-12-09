import javafx.application.Platform;

import java.awt.AWTException;
import java.awt.Image;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TrayIcon;
//tray icon deps
import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStream;
//darkmode(win) detection
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinReg;

// System Tray: double-click/right-click>Settings for settings
public class TrayMenu {

    private final SettingsPage settingsPage;
    private final InputTracker inputTracker;

    public TrayMenu(SettingsPage settingsPage, InputTracker inputTracker) {
        this.settingsPage = settingsPage;
        this.inputTracker = inputTracker;
    }

    public void install() {
        if (!SystemTray.isSupported()) {
            System.out.println("[TrayMenu] System tray not supported on this system");
            return;
        }
        //image loding code
        Image image = loadIcon();
        if (image == null) {
            return;
        }

        MenuItem settings = new MenuItem("Settings");
        settings.addActionListener(e -> settingsPage.show());

        MenuItem quit = new MenuItem("Stop Program");
        quit.addActionListener(e -> {
            inputTracker.stop();
            Platform.exit();
            System.exit(0); // also runs the shutdown hook in Main
        });

        PopupMenu menu = new PopupMenu();
        menu.add(settings);
        menu.addSeparator();
        menu.add(quit);

        TrayIcon icon = new TrayIcon(image, "Automation Assistant", menu);
        icon.setImageAutoSize(true);
        icon.addActionListener(e -> settingsPage.show()); // double-click

        try {
            SystemTray.getSystemTray().add(icon);
        } catch (AWTException e) {
            System.out.println("[TrayMenu] Couldn't add tray icon: " + e.getMessage());
        }
    }

    private static boolean isDarkTheme() {
        String os = System.getProperty("os.name", "").toLowerCase();
        try {
            if (os.contains("win")) {
                return WindowsTheme.isDark();
            }
            if (os.contains("linux")) {
                return KDEIsDark();
            }
        } catch (Throwable t) {
            //unsupported platform
        }
        return false;
    }
    private static class WindowsTheme {
        static boolean isDark() {
            //SystemUsesLightTheme is for system/shell darkmode
            return Advapi32Util.registryGetIntValue(WinReg.HKEY_CURRENT_USER,
                    "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                    "SystemUsesLightTheme") == 0;
        }
    }
    private static boolean KDEIsDark() throws IOException {
        Process p = new ProcessBuilder("kreadconfig6", "--file", "kdeglobals",
                "--group", "General", "--key", "ColorScheme").start();
        return new String(p.getInputStream().readAllBytes()).toLowerCase().contains("dark");
    }


    // load tray-icon from classpath (src/main/resources/tray-icon.png).
    private static Image loadIcon() {
        if (isDarkTheme()) {
            Image dark = readIcon("/tray-icon-dark.png");
            if (dark != null) {
                return dark;
            }
            System.out.println("[TrayMenu] darkmode icon missing");
        }
        return readIcon("/tray-icon.png");
    }

    private static Image readIcon(String resource) {
        try (InputStream in = TrayMenu.class.getResourceAsStream(resource)) {
            if (in == null) {
                System.out.println("[TrayMenu] " + resource + " not found");
                return null;
            }
            Image image = ImageIO.read(in);
            if (image == null) {
                System.out.println("[TrayMenu] " + resource + " read error [null]");
            }
            return image;
        } catch (IOException e) {
            System.out.println("[TrayMenu] " + resource + " read error [IOException]" + e.getMessage());
            return null;
        }
    }
}

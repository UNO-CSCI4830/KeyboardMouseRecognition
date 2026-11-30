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

// System tray icon: double-click or right-click > Settings opens the settings page.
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

    // load tray-icon from classpath (src/main/resources/tray-icon.png).
    private static Image loadIcon() {
        try (InputStream in = TrayMenu.class.getResourceAsStream("/tray-icon.png")) {
            if (in == null) {
                System.out.println("[TrayMenu] tray-icon.png not found on the classpath");
                return null;
            }
            Image image = ImageIO.read(in);
            if (image == null) {
                System.out.println("[TrayMenu] tray-icon.png isn't a readable image");
            }
            return image;
        } catch (IOException e) {
            System.out.println("[TrayMenu] Couldn't read tray-icon.png: " + e.getMessage());
            return null;
        }
    }
}
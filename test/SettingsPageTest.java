import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class SettingsPageTest {

    private InputTracker tracker;
    private NotifPopup popup;
    private SettingsPage settingsPage;

    @BeforeEach
    void setUp() {
        settingsPage = null;
        assumeFalse(GraphicsEnvironment.isHeadless(), "JavaFX needs a display");

        tracker = new InputTracker();
        popup = new NotifPopup(tracker);
        settingsPage = new SettingsPage(popup, tracker); // also starts JavaFX
    }

    @AfterEach
    void tearDown() throws Exception {
        if (settingsPage == null) {
            return; // setUp was skipped
        }
        // cleanup+close settings windows for next tests
        onFx(() -> {
            for (Window window : new ArrayList<>(Window.getWindows())) {
                window.hide();
            }
            return null;
        });
    }

    @Test
    void show_opensSettingsWindow() throws Exception {
        assertNotNull(openSettingsWindow());
    }

    @Test
    void save_validTimeoutUpdatesPopup() throws Exception {
        Scene scene = openSettingsWindow().getScene();

        onFx(() -> {
            ((TextField) scene.lookup(".text-field")).setText("12");
            ((Button) scene.lookup(".button")).fire(); // first button is SaveChanges
            return null;
        });

        assertEquals(12_000, popup.getTimeoutMs());
    }

    @Test
    void save_recordingCheckboxUpdatesTracker() throws Exception {
        Scene scene = openSettingsWindow().getScene();

        onFx(() -> {
            ((CheckBox) scene.lookup(".check-box")).setSelected(false);
            ((Button) scene.lookup(".button")).fire();
            return null;
        });

        assertFalse(tracker.isRecording());
    }

    @Test
    void save_invalidTimeoutKeepsPreviousTimeout() throws Exception {
        popup.setTimeoutMs(7_420);
        Scene scene = openSettingsWindow().getScene();

        onFx(() -> {
            ((TextField) scene.lookup(".text-field")).setText("abc");
            ((Button) scene.lookup(".button")).fire();
            return null;
        });

        assertEquals(7_420, popup.getTimeoutMs());
    }

    // "Quit application" calls exit(0) which kills JUnit

    // Runs the code on JavaFX threads
    private static <T> T onFx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(5, TimeUnit.SECONDS);
    }

    //5s wait to create settings window
    private Stage openSettingsWindow() throws Exception {
        settingsPage.show();
        long deadline = System.currentTimeMillis() + 5_000;
        while (System.currentTimeMillis() < deadline) {
            Stage stage = onFx(() -> {
                for (Window window : Window.getWindows()) {
                    if (window instanceof Stage && window.isShowing() && "Settings".equals(((Stage) window).getTitle())) {
                        return (Stage) window;
                    }
                }
                return null;
            });
            if (stage != null) {
                return stage;
            }
            Thread.sleep(20);
        }
        return fail("Settings window didn't open");
    }
}

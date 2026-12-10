import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.stage.Window;

class SettingsPageTest {

    private static final String TEST_DB = "test.db";

    private InputTracker tracker;
    private HotKeyState hotkeystate; 
    private NotifPopup popup;
    private SequenceStore sequencemart;
    private SequenceLearner learner;
    private PatternDetector detector;
    private SettingsPage settingsPage;

    @BeforeEach
    void setUp() throws IOException {
        settingsPage = null;
        sequencemart = null;
        assumeFalse(GraphicsEnvironment.isHeadless(), "JavaFX needs a display");

        deleteTestDb(); //clear test DBs

        hotkeystate = new HotKeyState();
        SettingsPage.applyDefaults(hotkeystate);
        tracker = new InputTracker();
        popup = new NotifPopup(tracker, hotkeystate);
        sequencemart = new SequenceStore(TEST_DB);
        learner = new SequenceLearner(sequencemart);
        detector = new PatternDetector(sequencemart, tracker);
        settingsPage = new SettingsPage(popup, tracker, learner, detector, hotkeystate); // also starts JavaFX
		System.setProperty("automation.config", Path.of("test-config.ini").toString());
    }

    @AfterEach
    void tearDown() throws Exception {
        if (settingsPage != null) {
            // cleanup+close settings windows for next tests
            onFx(() -> {
                for (Window window : new ArrayList<>(Window.getWindows())) {
                    window.hide();
                }
                return null;
            });
        }
        if (sequencemart != null) {
            sequencemart.close();
            deleteTestDb();
        }
		System.clearProperty("automation.config");
        Files.deleteIfExists(Path.of("test-config.ini"));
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
            ((Button) scene.lookup("#save")).fire();
            return null;
        });

        assertEquals(12_000, popup.getTimeoutMs());
    }

    @Test
    void save_recordingCheckboxUpdatesTracker() throws Exception {
        Scene scene = openSettingsWindow().getScene();

        onFx(() -> {
            ((CheckBox) scene.lookup(".check-box")).setSelected(false);
            ((Button) scene.lookup("#save")).fire();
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
            ((Button) scene.lookup("#save")).fire();
            return null;
        });

        assertEquals(7_420, popup.getTimeoutMs());
    }

    // "Quit application" calls exit(0) which kills JUnit

    private static void deleteTestDb() throws IOException {
        for (String suffix : new String[] { "", "-wal", "-shm" }) {
            Files.deleteIfExists(Path.of(TEST_DB + suffix));
        }
    }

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

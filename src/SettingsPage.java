//JavaFX import hell
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class SettingsPage {

    private final NotifPopup notifPopup;
    private final InputTracker inputTracker;

    public SettingsPage(NotifPopup notifPopup, InputTracker inputTracker) {
        this.notifPopup = notifPopup;
        this.inputTracker = inputTracker;

        // Start JavaFX
        try {
            Platform.startup(() -> {});
        } catch (IllegalStateException alreadyStarted) {
            // already running error
        }
        // Keep JavaFX alive after settings window closes
        Platform.setImplicitExit(false);
    }

    // Open settings window
    public void show() {
        Platform.runLater(this::showWindow);
    }

    private void showWindow() {
        CheckBox recording = new CheckBox("Action Recording Enabled:");
        recording.setSelected(inputTracker.isRecording());

        TextField timeout = new TextField(String.valueOf(notifPopup.getTimeoutMs() / 1000));
        timeout.setPrefColumnCount(4);

        Label error = new Label();
        Button save = new Button("Save Config and Exit Menu");

        Button quit = new Button("Quit application");
        quit.setOnAction(e -> {
            inputTracker.stop(); //exit routine
            Platform.exit();
            System.exit(0);
        });

        VBox root = new VBox(10, recording, new Label("Popup timeout (seconds):"), timeout, save, error,
                new Separator(), quit);
        root.setPadding(new Insets(15));

        Stage stage = new Stage();
        stage.setTitle("Settings");
        stage.setScene(new Scene(root));

        save.setOnAction(e -> {
            try {
                int seconds = Integer.parseInt(timeout.getText().trim());
                if (seconds <= 0) {
                    throw new NumberFormatException();
                }
                notifPopup.setTimeoutMs(seconds * 1000);
                inputTracker.setRecording(recording.isSelected());
                stage.close();
            } catch (NumberFormatException ex) {
                error.setText("Timeout must be an integer above 0");
            }
        });

        stage.show();
    }
}
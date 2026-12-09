//JavaFX import hell
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import java.io.IOException;

public class SettingsPage {
    // factory defaults, same as the original values in each class
    private static final int DEFAULT_TIMEOUT_S = 15;
    private static final int DEFAULT_MIN_MATCH = 12;
    private static final int DEFAULT_MIN_SEQ = 36;
    private static final int DEFAULT_MAX_SEQ = 80;

    // slider upper bound so you don't need an 8k monitor to adjust correctly
    private static final int SLIDER_MAX = Math.min(200, InputTracker.MAX_RECORDED);

    private final NotifPopup notifPopup;
    private final InputTracker inputTracker;
    private final SequenceLearner sequenceLearner;
    private final PatternDetector patternDetector;

    public SettingsPage(NotifPopup notifPopup, InputTracker inputTracker, SequenceLearner sequenceLearner, PatternDetector patternDetector) {
        this.notifPopup = notifPopup;
        this.inputTracker = inputTracker;
        this.sequenceLearner = sequenceLearner;
        this.patternDetector = patternDetector;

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

    // Whole-number slider from 1 to SLIDER_MAX
    private static Slider makeSlider(int current) {
        Slider s = new Slider(1, SLIDER_MAX, Math.max(1, Math.min(current, SLIDER_MAX)));
        s.setMajorTickUnit(1);
        s.setMinorTickCount(0);
        s.setSnapToTicks(true);
        s.setBlockIncrement(1);
        s.setPrefWidth(250);
        return s;
    }

    // Slider with a live value readout beside it
    private static HBox row(Slider s) {
        Label value = new Label();
        value.setMinWidth(30);
        value.textProperty().bind(s.valueProperty().asString("%.0f"));
        return new HBox(10, s, value);
    }

    // Keeps lower <= upper: that's how sliders should work!
    private static void link(Slider lower, Slider upper) {
        lower.valueProperty().addListener((o, old, v) -> {
            if (v.doubleValue() > upper.getValue()) {
                upper.setValue(v.doubleValue());
            }
        });
        upper.valueProperty().addListener((o, old, v) -> {
            if (v.doubleValue() < lower.getValue()) {
                lower.setValue(v.doubleValue());
            }
        });
    }

    private void showWindow() {
        CheckBox recording = new CheckBox("Action Recording Enabled:");
        recording.setSelected(inputTracker.isRecording());

        TextField timeout = new TextField(String.valueOf(notifPopup.getTimeoutMs() / 1000));
        timeout.setPrefColumnCount(4);

        Slider minMatch = makeSlider(patternDetector.getMinMatchLength());
        Slider minSeq = makeSlider(sequenceLearner.getMinSequenceLength());
        Slider maxSeq = makeSlider(sequenceLearner.getMaxSequenceLength());

        // keep slider bounds linked
        link(minMatch, minSeq);
        link(minSeq, maxSeq);

        Label error = new Label();
        //reset button
        Button reset = new Button("Reset to defaults");
        reset.setOnAction(e -> {
            recording.setSelected(true);
            timeout.setText(String.valueOf(DEFAULT_TIMEOUT_S));
            // max, then min, then match: the linked sliders can't push each other into a bad state
            maxSeq.setValue(DEFAULT_MAX_SEQ);
            minSeq.setValue(DEFAULT_MIN_SEQ);
            minMatch.setValue(DEFAULT_MIN_MATCH);
            error.setText("");
        });
        reset.setId("reset"); //JUNIT labels

        Button save = new Button("Save Config and Exit Menu");
        save.setId("save");

        Button quit = new Button("Quit application");
        quit.setOnAction(e -> {
            inputTracker.stop(); //exit routine
            Platform.exit();
            System.exit(0);
        });
        quit.setId("quit");

        VBox root = new VBox(10, recording,
                new Label("Popup timeout (seconds):"), timeout,
                new Label("Min match length (actions before a popup):"), row(minMatch),
                new Label("Min sequence length (actions to save a sequence):"), row(minSeq),
                new Label("Max sequence length (longest sequence searched):"), row(maxSeq),
                reset, save, error, new Separator(), quit);
        root.setPadding(new Insets(15));

        Stage stage = new Stage();
        stage.setTitle("Settings");
        stage.setScene(new Scene(root));

        save.setOnAction(e -> {
            try {
                // parse everything first so errors don't ruin the settings
                int seconds = Integer.parseInt(timeout.getText().trim());
                if (seconds <= 0) {
                    throw new NumberFormatException();
                }
                // max first then min so sliders don't combust into flames
                sequenceLearner.setMaxSequenceLength((int) Math.round(maxSeq.getValue()));
                sequenceLearner.setMinSequenceLength((int) Math.round(minSeq.getValue()));
                patternDetector.setMinMatchLength((int) Math.round(minMatch.getValue()));
                notifPopup.setTimeoutMs(seconds * 1000);
                inputTracker.setRecording(recording.isSelected());
				try {
                    Config.save(notifPopup, inputTracker, sequenceLearner, patternDetector);
                } catch (IOException ex) {
                    error.setText("Applied, but couldn't write config.ini: " + ex.getMessage());
                    return; // keep the window open so the message is seen
                }
                stage.close();
            } catch (NumberFormatException ex) {
                error.setText("Timeout must be an integer above 0");
            }
        });

        stage.show();
    }
}
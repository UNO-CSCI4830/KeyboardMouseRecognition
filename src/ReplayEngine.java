import java.awt.Robot;
import java.awt.event.InputEvent;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public class ReplayEngine {

    private static final long STOP_CHECK_INTERVAL_MS = 20;

    private Robot robot;

    private volatile boolean stopRequested = false;
    private final Set<Integer> keysHeld = new HashSet<>();
    private final HotKeyState hotkeyState;

    public ReplayEngine(HotKeyState hotkeyState) {
        this.hotkeyState = hotkeyState; 
        try {
            robot = new Robot();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public void stop() {
        stopRequested = true;
    }

    public void replay(List<Action> actions) {
        stopRequested = false;
        hotkeyState.consumeStopReplay();

        try {
            for (Action action : actions) {
                waitForActionDelay(action.getDelayMs());

                if (stopRequested || hotkeyState.consumeStopReplay()) {
                    break;
                }

                execute(action);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            for (int keyCode : keysHeld) {
                robot.keyRelease(keyCode);
            }

            keysHeld.clear();
        }
    }

    private void waitForActionDelay(int delayMs) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(delayMs);
        long checkInterval = TimeUnit.MILLISECONDS.toNanos(STOP_CHECK_INTERVAL_MS);
        long remaining = deadline - System.nanoTime();

        while (!stopRequested && remaining > 0) {
            TimeUnit.NANOSECONDS.sleep(Math.min(remaining, checkInterval));
            remaining = deadline - System.nanoTime();
        }
    }

    // Switch statement determines Action Type, methods within cases translate to readable robot instructions
    private void execute(Action action) {
        switch(action.getType()) {

            case KEY_PRESS:
                if (!action.hasKeyCode()) {
                    throw new IllegalArgumentException("Missing key code for: " + action);
                }

                robot.keyPress(action.getKeyCode());
                keysHeld.add(action.getKeyCode());
                break;

            case KEY_RELEASE:
                if (!action.hasKeyCode()) {
                    throw new IllegalArgumentException("Missing key code for: " + action);
                }

                robot.keyRelease(action.getKeyCode());
                keysHeld.remove(action.getKeyCode());
                break;

            case MOUSE_MOVE:
                moveMouse(action.getValue());
                break;

            case MOUSE_CLICK:
                clickMouse(action.getValue());
                break;

            case MOUSE_SCROLL:
                scrollMouse(action.getValue());
                break;

            default:
                throw new IllegalArgumentException("Unsupported action type: " + action.getType());
        }
    }


    private void clickMouse(String value) {

        String[] parts = value.split("@");

        if (parts.length > 2) {
            throw new IllegalArgumentException("Invalid click format: " + value);
        }

        String click_button = parts[0];

        // Move to recorded location first if coordinates exist.
        if (parts.length == 2) {
            moveMouse(parts[1]);
        }

        switch (click_button.toUpperCase()) {

            case "LEFT":
                robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
                robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
                break;

            case "RIGHT":
                robot.mousePress(InputEvent.BUTTON3_DOWN_MASK);
                robot.mouseRelease(InputEvent.BUTTON3_DOWN_MASK);
                break;

            case "MIDDLE":
                robot.mousePress(InputEvent.BUTTON2_DOWN_MASK);
                robot.mouseRelease(InputEvent.BUTTON2_DOWN_MASK);
                break;

            default:
                throw new IllegalArgumentException("Unsupported mouse button: " + value);
        }
    }

    private void moveMouse(String position) {

        String[] coords = position.split(",");

        int x = Integer.parseInt(coords[0]);
        int y = Integer.parseInt(coords[1]);
        robot.mouseMove(x, y);
    }

    private void scrollMouse(String value) {

        int amount = Integer.parseInt(value);

        robot.mouseWheel(amount);
    }
}
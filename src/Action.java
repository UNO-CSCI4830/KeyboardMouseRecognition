// One keyboard or mouse action done by the user.
// value examples: "CTRL" for a key, "LEFT@500,300" for a click
public class Action {

    public static final int NO_KEY_CODE = -1;

    // clicks this close together (in pixels) count as the same click,
    // since nobody clicks the exact same pixel twice
    public static final int CLICK_TOLERANCE_PX = 10;
    private static final String ARROW_UP   = "\uD83E\uDC45"; // 🡅
    private static final String ARROW_DOWN = "\uD83E\uDC47"; // 🡇

    private final ActionType type;
    private final String value;
    private final int keyCode;
    private final long timestamp;
    private final int delayMs;       // time since the previous action
    private final String windowInfo; // title of the active window

    public Action(ActionType type, String value) {
        this(type, value, NO_KEY_CODE, System.currentTimeMillis(), 0, "");
    }

    public Action(ActionType type, String value, long timestamp) {
        this(type, value, NO_KEY_CODE, timestamp, 0, "");
    }

    public Action(ActionType type, String value, int keyCode, long timestamp) {
        this(type, value, keyCode, timestamp, 0, "");
    }

    // used by SequenceStore when loading from the database
    public Action(ActionType type, String value, int keyCode, int delayMs, String windowInfo) {
        this(type, value, keyCode, 0, delayMs, windowInfo);
    }

    public Action(ActionType type, String value, int keyCode, long timestamp, int delayMs, String windowInfo) {
        if (type == null) {
            throw new IllegalArgumentException("Action type can't be null");
        }
        if (value == null) {
            throw new IllegalArgumentException("Action value can't be null");
        }
        if (delayMs < 0) {
            throw new IllegalArgumentException("Delay can't be negative: " + delayMs);
        }
        this.type = type;
        this.value = value;
        // SQLite returns 0 for a NULL KeyCode, and no real key code is 0 or less
        this.keyCode = (keyCode > 0) ? keyCode : NO_KEY_CODE;
        this.timestamp = timestamp;
        this.delayMs = delayMs;
        this.windowInfo = (windowInfo == null) ? "" : windowInfo;
    }

    public Action withDelayMs(int newDelayMs) {
        return new Action(type, value, keyCode, timestamp, newDelayMs, windowInfo);
    }

    public ActionType getType() {
        return type;
    }

    public String getValue() {
        return value;
    }

    public int getKeyCode() {
        return keyCode;
    }

    public boolean hasKeyCode() {
        return keyCode != NO_KEY_CODE;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public int getDelayMs() {
        return delayMs;
    }

    public String getWindowInfo() {
        return windowInfo;
    }

    // Only type and value count, so timing doesn't matter. Window is left out
    // because titles change often (e.g. "Book1 - Excel" vs "Book2 - Excel").
    // Clicks match if they're the same button and within CLICK_TOLERANCE_PX.
    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof Action)) {
            return false;
        }
        Action other = (Action) obj;
        if (this.type != other.type) {
            return false;
        }
        if (type == ActionType.MOUSE_CLICK) {
            return clicksMatch(this.value, other.value);
        }
        return this.value.equals(other.value);
    }

    // "LEFT@500,300" and "LEFT@505,296" are the same click
    private static boolean clicksMatch(String a, String b) {
        int[] p = clickPosition(a);
        int[] q = clickPosition(b);
        if (p == null || q == null) {
            return a.equals(b); // not in BUTTON@x,y format, compare exactly
        }
        return clickButton(a).equals(clickButton(b))
                && Math.abs(p[0] - q[0]) <= CLICK_TOLERANCE_PX
                && Math.abs(p[1] - q[1]) <= CLICK_TOLERANCE_PX;
    }

    private static String clickButton(String value) {
        int at = value.indexOf('@');
        return at < 0 ? value : value.substring(0, at);
    }

    private static int[] clickPosition(String value) {
        int at = value.indexOf('@');
        int comma = value.indexOf(',', at + 1);
        if (at < 0 || comma < 0) {
            return null;
        }
        try {
            int x = Integer.parseInt(value.substring(at + 1, comma).trim());
            int y = Integer.parseInt(value.substring(comma + 1).trim());
            return new int[] {x, y};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public int hashCode() {
        // clicks that are close together have to get the same hash,
        // so only the button counts for clicks
        if (type == ActionType.MOUSE_CLICK) {
            return type.hashCode() * 31 + clickButton(value).hashCode();
        }
        return type.hashCode() * 31 + value.hashCode();
    }

    @Override
    public String toString() {
        return type + "(" + value + ")";
    }
	
	public String toStringPretty() {
    if (type == ActionType.KEY_PRESS) {
        return ARROW_DOWN + " " + value; // A 🡇
    }
    if (type == ActionType.KEY_RELEASE) {
        return ARROW_UP + " " + value; // A 🡅
    }
    if (type == ActionType.MOUSE_SCROLL) {
        //positive = down, negative = up
        return "SCROLL " + (value.startsWith("-") ? ARROW_UP : ARROW_DOWN);
    }
	if (type == ActionType.MOUSE_CLICK) {
		String[] p = value.split("@", 2);
		if (p.length == 2 && !p[0].isEmpty()) {
			return p[0].substring(0, 1).toUpperCase() + p[0].substring(1).toLowerCase()
					+ " Click @ " + p[1];
		}
	}
    return toString(); // catchall for anything that ISN'T changed to look nice
}

}

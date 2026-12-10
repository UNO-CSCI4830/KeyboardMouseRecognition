import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SequenceStore {

    private final Connection connection;
    private final List<Sequence> sequences = new ArrayList<>();
    private final List<Sequence> activeSequences = new ArrayList<>();

    // ACTIVE_THRESHOLD determines how many times a sequence must be repeated before it can be considered for matching.
    // ACTIVE_THRESHOLD would work as a settings value.
    private static final int ACTIVE_THRESHOLD = 2;
    // MAX_CANDIDATE_SEQUENCES determines how many random sequences can be recorded before sequences need to be removed.
    // MAX_CANDIDATE_SEQUENCES would work as a settings value (so users can trade off between storage and performance).
    private static final int MAX_CANDIDATE_SEQUENCES = 10000;
    //we don't use String anymore
    @Deprecated
    public SequenceStore(String databaseFile) {
        this(databaseFile, null, true);
    }

    //CHACHA20 encrypt
    public SequenceStore(String databaseFile, char[] password) {
        this(databaseFile, password, false);
    }

    private SequenceStore(String databaseFile, char[] password, boolean unencryptedCompatibility) {
        if (!unencryptedCompatibility && (password == null || password.length == 0)) {
            throw new IllegalArgumentException("Database password cannot be empty.");
        }

        Path location = Path.of(databaseFile).toAbsolutePath();
        try {
            this.connection = openDatabase(location, password);
        } catch (SQLException e) {
            throw new RuntimeException(
                    unencryptedCompatibility
                            ? "Unable to connect to SQLite database."
                            : "Unable to open the encrypted SQLite database. Check the password, cipher compatibility, and database integrity; existing plaintext databases are not converted.",
                    e);
        }

        try {
            try (Statement stmt = connection.createStatement()) {
                stmt.execute("PRAGMA foreign_keys = ON");
                // WAL + NORMAL makes each commit much faster (doesn't wait on a full disk flush every time)
                stmt.execute("PRAGMA journal_mode = WAL");
                stmt.execute("PRAGMA synchronous = NORMAL");
            }
            initializeSchema();
            loadSequencesFromDatabase();
        } catch (SQLException e) {
            RuntimeException failure = new RuntimeException(
                    "Failed to configure or initialize the SQLite database.", e);
            try {
                connection.close();
            } catch (SQLException closeError) {
                failure.addSuppressed(closeError);
            }
            throw failure;
        } catch (RuntimeException e) {
            try {
                connection.close();
            } catch (SQLException closeError) {
                e.addSuppressed(closeError);
            }
            throw e;
        }
    }

    //open encrypted connection
    private static Connection openDatabase(Path file, char[] password) throws SQLException {
        Connection opened = DriverManager.getConnection("jdbc:sqlite:" + file);
        boolean success = false;
        try {
            if (password != null) {
                setCipher(opened);
                applyPasswordKey(opened, password);
                // PRAGMA key succeeds before the key is actually used
                verifyDatabaseReadable(opened);
            }
            success = true;
            return opened;
        } finally {
            if (!success) {
                try {
                    opened.close();
                } catch (SQLException ignored) {
                    //Preserve the original connection/configuration exceptions
                }
            }
        }
    }

    private static void setCipher(Connection connection) throws SQLException {
        //Select Chacha20
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("PRAGMA cipher = 'chacha20'");
        }
    }

    private static void applyPasswordKey(Connection connection, char[] password) throws SQLException {
        StringBuilder sql = new StringBuilder("PRAGMA key = '");
        for (char character : password) {
            if (character == '\0') {
                throw new IllegalArgumentException("Database password cannot contain a NUL character.");
            }
            if (character == '\'') {
                sql.append("''"); // Escape SQL string-literal quotes.
            } else {
                sql.append(character);
            }
        }
        sql.append('\'');

        try (Statement stmt = connection.createStatement()) {
            stmt.execute(sql.toString());
        }
    }

    private static void verifyDatabaseReadable(Connection connection) throws SQLException {
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT count(*) FROM sqlite_master")) {
            if (!rs.next()) {
                throw new SQLException("SQLite did not return the schema verification result.");
            }
        }
    }

    private void initializeSchema() {
        try (InputStream in = SequenceStore.class.getResourceAsStream("/schema.sql")) {
            if (in == null) {
                throw new IOException("schema.sql not found on the classpath");
            }
            String schema = new String(in.readAllBytes(), StandardCharsets.UTF_8);

            try (Statement stmt = connection.createStatement()) {

                for (String statement : schema.split(";")) {

                    String sql = statement.trim();

                    if (!sql.isEmpty()) {
                        stmt.execute(sql);
                    }
                }
            }

        } catch (Exception e) {
            throw new RuntimeException("Failed to initialize database schema.",e);
        }
    }

    private void loadSequencesFromDatabase() {

        sequences.clear();
        activeSequences.clear();

        String sql =
                """
                SELECT SequenceID
                FROM Sequence
                ORDER BY SequenceID
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql);
            ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {

                int sequenceId = rs.getInt("SequenceID");
                Sequence sequence = getSequence(sequenceId);
                sequences.add(sequence);

                SequenceStats stats = getSequenceStats(sequenceId);
                if (stats.getOccurrenceCount() >= ACTIVE_THRESHOLD) {
                    activeSequences.add(sequence);
                }
            }

        } catch (SQLException e) {
            throw new RuntimeException("Failed to load sequences.",e);
        }
    }

    public void saveSequence(Sequence sequence) {
        saveSequences(List.of(sequence));
    }

    // saves all the sequences in one transaction (much faster than one commit per sequence)
    public void saveSequences(List<Sequence> newSequences) {

        if (newSequences.isEmpty()) {
            return;
        }

        String sequenceSql = "INSERT INTO Sequence DEFAULT VALUES";
        String actionSql =
            """
            INSERT INTO Action
            (
                SequenceID,
                ActionOrder,
                ActionType,
                ActionValue,
                KeyCode,
                DelayMs,
                WindowInfo
            )
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

        String statsSql = """
                INSERT INTO SequenceStats
                (
                    SequenceID
                )
                VALUES (?)
                """;

        try (
            PreparedStatement sequenceStmt = connection.prepareStatement(sequenceSql, Statement.RETURN_GENERATED_KEYS);
            PreparedStatement actionStmt = connection.prepareStatement(actionSql);
            PreparedStatement statsStmt = connection.prepareStatement(statsSql)
        ) {

            connection.setAutoCommit(false);

            for (Sequence sequence : newSequences) {

                sequenceStmt.executeUpdate();

                try (ResultSet generatedKeys = sequenceStmt.getGeneratedKeys()) {

                    if (!generatedKeys.next()) {
                        throw new SQLException("Failed to create sequence.");
                    }

                    int sequenceId = generatedKeys.getInt(1);
                    sequence.setId(sequenceId);

                    statsStmt.setInt(1, sequenceId);
                    statsStmt.executeUpdate();

                    List<Action> actions = sequence.getActions();
                    for (int i = 0; i < actions.size(); i++) {

                        Action action = actions.get(i);
                        actionStmt.setInt(1, sequenceId);
                        actionStmt.setInt(2, i);
                        actionStmt.setString(3, action.getType().name());
                        actionStmt.setString(4, action.getValue());

                        if (action.hasKeyCode()) {
                            actionStmt.setInt(5, action.getKeyCode());
                        } else {
                            actionStmt.setNull(5, Types.INTEGER);
                        }

                        actionStmt.setInt(6, action.getDelayMs());
                        actionStmt.setString(7, action.getWindowInfo());
                        actionStmt.addBatch();
                    }
                    actionStmt.executeBatch();
                }
            }
            connection.commit();
            sequences.addAll(newSequences);

        } catch (SQLException e) {

            try {
                connection.rollback();
            } catch (SQLException ignored) {
            }
            throw new RuntimeException("Failed to save sequence.", e);
        // Ensures the autoCommit is set back to the state it was.
        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException ignored) {
            }
        }
        pruneSequences();
    }

    public Sequence getSequence(int id) {
        Sequence sequence = new Sequence();
        sequence.setId(id);

        String sql =
                """
                SELECT *
                FROM Action
                WHERE SequenceID = ?
                ORDER BY ActionOrder
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setInt(1, id);

            try (ResultSet rs = stmt.executeQuery()) {

                while (rs.next()) {
                    Action action = new Action(
                        ActionType.valueOf(rs.getString("ActionType")),
                        rs.getString("ActionValue"),
                        rs.getInt("KeyCode"),
                        rs.getInt("DelayMs"),
                        rs.getString("WindowInfo"));

                    sequence.addAction(action);
                }
            }
            return sequence;

        } catch (SQLException e) {
            throw new RuntimeException("Failed to retrieve sequence.", e);
        }
    }

    public List<Sequence> getSequences() {
        return Collections.unmodifiableList(sequences);
    }

    public List<Sequence> getActiveSequences() {
        return Collections.unmodifiableList(activeSequences);
    }

    public void deleteSequence(int id) {

        String sql =
                """
                DELETE FROM Sequence
                WHERE SequenceID = ?
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setInt(1, id);
            stmt.executeUpdate();
            sequences.removeIf(s -> s.getId() == id);
            activeSequences.removeIf(s -> s.getId() == id);

        } catch (SQLException e) {
            throw new RuntimeException("Failed to delete sequence.", e);
        }
    }

    public SequenceStats getSequenceStats(int id) {

        String sql =
                """
                SELECT *
                FROM SequenceStats
                WHERE SequenceID = ?
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setInt(1, id);

            try (ResultSet rs = stmt.executeQuery()){

                if (!rs.next()) {
                    return null;
                }

                return new SequenceStats(
                    rs.getInt("SequenceID"),
                    rs.getInt("DetectionCount"),
                    rs.getInt("ApprovalCount"),
                    rs.getInt("DismissalCount"),
                    rs.getDouble("ReplaySpeed"),
                    rs.getInt("OccurrenceCount")
                );
            }

        } catch (SQLException e) {
            throw new RuntimeException("Failed to retrieve sequence stats.", e);
        }
    }

    public void recordApproval(int id) {

        String sql =
                """
                UPDATE SequenceStats
                SET ApprovalCount = ApprovalCount + 1
                WHERE SequenceID = ?
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setInt(1, id);
            stmt.executeUpdate();

        } catch (SQLException e) {
            throw new RuntimeException("Failed to record approval.", e);
        }
    }

    public void recordDismissal(int id) {

        String sql =
                """
                UPDATE SequenceStats
                SET DismissalCount = DismissalCount + 1
                WHERE SequenceID = ?
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setInt(1, id);
            stmt.executeUpdate();

        } catch (SQLException e) {
            throw new RuntimeException("Failed to record dismissal.",e);
        }
    }

    public void recordDetection(int id) {

        String sql =
                """
                UPDATE SequenceStats
                SET DetectionCount = DetectionCount + 1
                WHERE SequenceID = ?
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setInt(1, id);
            stmt.executeUpdate();

        } catch (SQLException e) {
            throw new RuntimeException("Failed to record detection.",e);
        }
    }

    public void updateReplaySpeed(int id, double replaySpeed) {

        String sql =
                """
                UPDATE SequenceStats
                SET ReplaySpeed = ?
                WHERE SequenceID = ?
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setDouble(1, replaySpeed);
            stmt.setInt(2, id);

            stmt.executeUpdate();

        } catch (SQLException e) {
            throw new RuntimeException("Failed to update replay speed.",e);
        }
    }

    public void incrementOccurrences(int id) {
        String sql = """
                UPDATE SequenceStats
                SET OccurrenceCount = OccurrenceCount + 1
                WHERE SequenceID = ?
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {

            stmt.setInt(1, id);
            stmt.executeUpdate();

            SequenceStats stats = getSequenceStats(id);

            if (stats == null) {
                throw new RuntimeException("Attempted to increment occurrences for nonexistent sequence " + id);
            }

            if (stats.getOccurrenceCount() == ACTIVE_THRESHOLD) {

                Sequence sequence = sequences.stream()
                        .filter(s -> s.getId() == id)
                        .findFirst()
                        .orElse(null);

                if (sequence != null && !activeSequences.contains(sequence)) {
                    activeSequences.add(sequence);
                }
            }

        } catch (SQLException e) {
            throw new RuntimeException("Failed to record occurrence.", e);
        }
    }

    private void pruneSequences() {

        int extra = (sequences.size() - activeSequences.size()) - MAX_CANDIDATE_SEQUENCES;

        if (extra <= 0) {
            return;
        }

        // Removes the oldest non-active sequences, all in one transaction.
        // sequences is in save order, so the first non-active ones are the oldest.
        Set<Integer> activeIds = new HashSet<>();
        for (Sequence sequence : activeSequences) {
            activeIds.add(sequence.getId());
        }

        Set<Integer> toDelete = new HashSet<>();
        for (Sequence sequence : sequences) {
            if (toDelete.size() == extra) {
                break;
            }
            if (!activeIds.contains(sequence.getId())) {
                toDelete.add(sequence.getId());
            }
        }

        String sql =
                """
                DELETE FROM Sequence
                WHERE SequenceID = ?
                """;

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {

            connection.setAutoCommit(false);

            for (int id : toDelete) {
                stmt.setInt(1, id);
                stmt.addBatch();
            }
            stmt.executeBatch();
            connection.commit();
            sequences.removeIf(s -> toDelete.contains(s.getId()));

        } catch (SQLException e) {

            try {
                connection.rollback();
            } catch (SQLException ignored) {
            }
            throw new RuntimeException("Failed to prune sequences.", e);
        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException ignored) {
            }
        }
    }

    public void close() {

        try {
            connection.close();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to close database connection.", e);
        }
    }
}

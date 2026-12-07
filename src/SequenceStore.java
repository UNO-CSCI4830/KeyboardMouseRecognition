import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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

    public SequenceStore(String databaseFile) {

        try {
            connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile);
            try (Statement stmt = connection.createStatement()) {
                stmt.execute("PRAGMA foreign_keys = ON");
            }
            initializeSchema();
            loadSequencesFromDatabase(); 

        } catch (SQLException e) {
            throw new RuntimeException("Unable to connect to SQLite database.",e);
        }
    }

    private void initializeSchema() {

        try {
            // Update this when we change file structure. 
            String schema = java.nio.file.Files.readString(java.nio.file.Path.of("src", "schema.sql"));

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

        try (
            PreparedStatement sequenceStmt = connection.prepareStatement(sequenceSql, Statement.RETURN_GENERATED_KEYS);
            PreparedStatement actionStmt = connection.prepareStatement(actionSql)
        ) {

            connection.setAutoCommit(false);

            sequenceStmt.executeUpdate();

            try (ResultSet generatedKeys = sequenceStmt.getGeneratedKeys()) {

                if (!generatedKeys.next()) {
                    throw new SQLException("Failed to create sequence.");
                }

                int sequenceId = generatedKeys.getInt(1);
                sequence.setId(sequenceId);

                String statsSql =
                    """
                    INSERT INTO SequenceStats
                    (
                        SequenceID
                    )
                    VALUES (?)
                    """;

                try (PreparedStatement statsStmt = connection.prepareStatement(statsSql)) {

                    statsStmt.setInt(1, sequenceId);
                    statsStmt.executeUpdate();
                }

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
            connection.commit();
            sequences.add(sequence); 
            pruneSequences();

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

        String sql =
            """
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

        int candidateCount = sequences.size() - activeSequences.size();

        if (candidateCount <= MAX_CANDIDATE_SEQUENCES) {
            return;
        }
        
        // This is a linear search that ends when the first non-active sequence is found. 
        // This is optimized enough unless the program is used long-term 
        // In which case a large number of active sequences could cause longer searches.
        // If that becomes a problem it may be worthwhile to have a way to prune active sequences.

        for (Sequence sequence : sequences) {

            if (!activeSequences.contains(sequence)) {

                deleteSequence(sequence.getId());
                return;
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
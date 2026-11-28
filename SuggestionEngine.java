import java.util.List;

/*
Chooses the sequence that is the strongest candidate for replay.
 */
public class SuggestionEngine {

    private static final double MATCH_LENGTH_WEIGHT = 0.40;
    private static final double FEEDBACK_WEIGHT = 0.50;
    private static final double DETECTION_WEIGHT = 0.10;

    private final SequenceStore sequenceStore;

    public SuggestionEngine() {
        this(null);
    }

    public SuggestionEngine(SequenceStore sequenceStore) {
        this.sequenceStore = sequenceStore;
    }

    /*
     Selects the best sequence match using a weighted score for match length,
     user feedback, and detection frequency.
     */
    public Sequence chooseBestMatch(List<Sequence> matches) {
        if (matches == null || matches.isEmpty()) {
            return null;
        }

        int maxLength = 0;
        for (Sequence candidate : matches) {
            if (candidate != null) {
                maxLength = Math.max(maxLength, candidate.size());
            }
        }

        Sequence best = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (Sequence candidate : matches) {
            if (candidate == null) {
                continue;
            }

            double candidateScore = score(candidate, getStats(candidate), maxLength);
            if (best == null || candidateScore > bestScore
                    || (candidateScore == bestScore && hasPreferredId(candidate, best))) {
                best = candidate;
                bestScore = candidateScore;
            }
        }

        return best;
    }

    private double score(Sequence sequence, SequenceStats stats, int maxLength) {
        double lengthScore = maxLength == 0 ? 0.0 : (double) sequence.size() / maxLength;
        if (stats == null) {
            return MATCH_LENGTH_WEIGHT * lengthScore;
        }

        long decisions = (long) stats.getApprovalCount() + stats.getDismissalCount();
        double approvalRate = decisions <= 0
                ? 0.0
                : (double) stats.getApprovalCount() / decisions;
        double decisionConfidence = decisions <= 0
                ? 0.0
                : (double) decisions / (decisions + 1.0);
        double feedbackScore = approvalRate * decisionConfidence;

        int detections = Math.max(0, stats.getDetectionCount());
        double detectionPopularity = (double) detections / (detections + 1.0);

        return MATCH_LENGTH_WEIGHT * lengthScore
                + FEEDBACK_WEIGHT * feedbackScore
                + DETECTION_WEIGHT * detectionPopularity;
    }

    private boolean hasPreferredId(Sequence candidate, Sequence current) {
        return candidate.getId() >= 0
                && (current.getId() < 0 || candidate.getId() < current.getId());
    }

    private SequenceStats getStats(Sequence sequence) {
        if (sequenceStore != null) {
            return sequenceStore.getSequenceStats(sequence.getId());
        }
        
        return null;
    }
}

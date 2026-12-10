import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SequenceStoreEncryptionTest {

    @Test
    void reopensWithSamePassword(@TempDir Path dir) {
        String db = dir.resolve("t.db").toString();

        new SequenceStore(db, "testpass".toCharArray()).close();

        assertDoesNotThrow(() -> new SequenceStore(db, "testpass".toCharArray()).close());
    }
}

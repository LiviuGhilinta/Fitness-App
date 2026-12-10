package ro.aifitness.coach;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ro.aifitness.coach.repository.ExerciseCatalog;
import tools.jackson.databind.ObjectMapper;

class ExerciseCatalogHealthTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void missingCatalogIsReportedWithoutThrowingFromHealthCheck() {
        ExerciseCatalog catalog = new ExerciseCatalog(temporaryDirectory.toString(), new ObjectMapper());

        ExerciseCatalog.Health health = catalog.health();

        assertFalse(health.available());
        assertEquals(0, health.exerciseCount());
        assertTrue(health.message().contains("EXERCISES_PATH"));
        assertThrows(IllegalStateException.class, catalog::entries);
    }
}

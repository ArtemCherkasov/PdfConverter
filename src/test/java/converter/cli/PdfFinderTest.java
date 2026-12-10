package converter.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfFinderTest {

    @TempDir
    Path workDir;

    @Test
    void findsFileByName() throws IOException {
        Files.writeString(workDir.resolve("first.pdf"), "one");
        Files.writeString(workDir.resolve("second.pdf"), "two");

        Optional<Path> found = PdfFinder.find(workDir, "second.pdf");

        assertTrue(found.isPresent());
        assertEquals(workDir.resolve("second.pdf").toAbsolutePath().normalize(),
                found.get().toAbsolutePath().normalize());
    }

    @Test
    void returnsEmptyForUnknownName() {
        assertTrue(PdfFinder.find(workDir, "missing.pdf").isEmpty());
    }

    @Test
    void returnsEmptyForDirectory() throws IOException {
        Files.createDirectory(workDir.resolve("sub"));

        assertTrue(PdfFinder.find(workDir, "sub").isEmpty());
    }
}

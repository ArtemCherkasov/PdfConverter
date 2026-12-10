package converter.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Механически проверяет правило зависимостей: домен и порты не знают о
 * библиотеках ввода-вывода и внешних слоях.
 */
class DomainPurityTest {

    private static final List<String> FORBIDDEN = List.of(
            "org.apache.pdfbox",
            "org.apache.poi",
            "org.apache.xmlbeans",
            "converter.application",
            "converter.adapters",
            "converter.cli");

    @Test
    void domainAndPortsDoNotDependOnOuterLayers() throws IOException {
        List<String> violations = new ArrayList<>();
        collect(Path.of("src/main/java/converter/domain"), violations);
        collect(Path.of("src/main/java/converter/port"), violations);

        assertTrue(violations.isEmpty(), "Нарушения зависимостей: " + violations);
    }

    private static void collect(Path root, List<String> violations) throws IOException {
        List<Path> files;
        try (Stream<Path> walk = Files.walk(root)) {
            files = walk.filter(path -> path.toString().endsWith(".java")).toList();
        }
        for (Path file : files) {
            String source = Files.readString(file);
            for (String forbidden : FORBIDDEN) {
                if (source.contains(forbidden)) {
                    violations.add(root.relativize(file) + " -> " + forbidden);
                }
            }
        }
    }
}

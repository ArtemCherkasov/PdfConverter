package converter.cli;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/** Поиск входного PDF-файла по явно указанному имени в рабочей папке. */
public final class PdfFinder {

    private PdfFinder() {
    }

    /**
     * Путь к файлу {@code fileName} в каталоге {@code dir}.
     * Пустой результат, если такого файла нет (или это не файл).
     */
    public static Optional<Path> find(Path dir, String fileName) {
        Path path = dir.resolve(fileName).normalize();
        return Files.isRegularFile(path) ? Optional.of(path) : Optional.empty();
    }
}

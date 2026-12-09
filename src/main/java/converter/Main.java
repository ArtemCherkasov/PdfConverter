package converter;

import converter.pdf.PdfFinder;
import converter.pipeline.ConversionResult;
import converter.pipeline.PdfTableConverter;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Точка входа. Вся работа выполняется в {@link PdfTableConverter};
 * здесь только выбор входного файла и вывод итоговой сводки.
 */
public final class Main {

    private static final Path WORK_DIR = Path.of("tmp");

    /** Имя входного PDF-файла в папке {@link #WORK_DIR}. */
    private static final String FILE_NAME = "from.pdf";

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        Optional<Path> pdf = PdfFinder.find(WORK_DIR, FILE_NAME);
        if (pdf.isEmpty()) {
            System.err.println("Файл не найден: " + WORK_DIR.resolve(FILE_NAME).toAbsolutePath());
            System.exit(2);
            return;
        }

        ConversionResult result = new PdfTableConverter().convert(pdf.get(), WORK_DIR);
        System.out.printf("PDF: %s%nТаблиц: %d%nDOCX: %s%n",
                result.pdf().getFileName(), result.tableCount(), result.docx());
    }
}

package converter.cli;

import converter.adapters.docx.DocxExporter;
import converter.adapters.pdfbox.PdfBoxDocumentReaderFactory;
import converter.adapters.xml.XmlTableExporter;
import converter.application.ConversionConfig;
import converter.application.ConversionPipeline;
import converter.application.ConversionResult;
import converter.application.service.DefaultTableDetector;
import converter.application.service.DefaultTextBinder;
import converter.application.service.DefaultTextBlockBuilder;
import converter.port.export.DocumentExporter;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Точка сборки CLI: выбирает входной файл, собирает конвейер с PDFBox-адаптерами
 * и экспортёрами DOCX/XML, печатает итоговую сводку.
 */
public final class CliRunner {

    private static final Path WORK_DIR = Path.of("tmp");

    /** Имя входного PDF-файла в папке {@link #WORK_DIR}. */
    private static final String FILE_NAME = "losss.pdf";

    private CliRunner() {
    }

    /** Запускает конвертацию и возвращает код возврата процесса. */
    public static int run() throws IOException {
        Logging.quietPdfBox();
        Optional<Path> pdf = PdfFinder.find(WORK_DIR, FILE_NAME);
        if (pdf.isEmpty()) {
            System.err.println("Файл не найден: " + WORK_DIR.resolve(FILE_NAME).toAbsolutePath());
            return 2;
        }

        ConversionPipeline pipeline = new ConversionPipeline(
                new PdfBoxDocumentReaderFactory(),
                new DefaultTableDetector(),
                new DefaultTextBinder(),
                new DefaultTextBlockBuilder());
        List<DocumentExporter> exporters = List.of(new DocxExporter(), new XmlTableExporter());
        // Выгрузка SVG пока не нужна. Чтобы включить, добавьте new SvgExporter() в список.

        ConversionResult result = pipeline.convert(
                new ConversionConfig(pdf.get(), WORK_DIR, exporters));
        System.out.printf("PDF: %s%nТаблиц: %d%nDOCX: %s%n",
                result.pdf().getFileName(), result.tableCount(), result.docx());
        return 0;
    }
}

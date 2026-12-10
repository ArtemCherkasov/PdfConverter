package converter.debug;

import converter.adapters.pdfbox.PdfBoxImageExtractor;
import converter.adapters.pdfbox.PdfBoxLineSegmentExtractor;
import converter.adapters.pdfbox.PdfBoxTextFragmentExtractor;
import converter.adapters.xml.XmlTableExporter;
import converter.application.service.DefaultTableDetector;
import converter.application.service.DefaultTextBinder;
import converter.application.service.DefaultTextBlockBuilder;
import converter.cli.Logging;
import converter.domain.geometry.PageLines;
import converter.domain.table.TableGraph;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Отладочная утилита: печатает количество найденных линий и таблиц по страницам.
 *
 * Детальный дамп сегментов и метрик в *.log / *.csv отключён — при необходимости
 * раскомментируйте соответствующие вызовы в {@link #dumpSegments(int, PageLines)}.
 *
 * Запуск: java -cp ... converter.debug.DebugMain [путь к PDF]
 */
public final class DebugMain {

    private static final Path DEFAULT_PDF = Path.of("tmp", "losss.pdf");

    /** Куда выгружать XML-дамп таблиц. */
    private static final Path XML_DIR = Path.of("tmp");

    private DebugMain() {
    }

    public static void main(String[] args) throws Exception {
        Logging.quietPdfBox();
        Path pdfPath = args.length > 0 ? Path.of(args[0]) : DEFAULT_PDF;
        try (PDDocument pdf = Loader.loadPDF(pdfPath.toFile())) {
            PdfBoxLineSegmentExtractor extractor = new PdfBoxLineSegmentExtractor();
            DefaultTableDetector detector = new DefaultTableDetector();
            List<TableGraph> tables = new ArrayList<>();

            for (int page = 0; page < pdf.getNumberOfPages(); page++) {
                PageLines lines = extractor.extractSegments(pdf.getPage(page));
                System.out.printf("Страница %d: вертикалей %d, горизонталей %d%n",
                        page + 1, lines.verticals().size(), lines.horizontals().size());
                tables.addAll(detector.detect(page, lines));
                dumpSegments(page, lines);
            }
            System.out.printf("Таблиц найдено: %d%n", tables.size());

            PdfBoxTextFragmentExtractor textExtractor = new PdfBoxTextFragmentExtractor(pdf);
            DefaultTextBinder binder = new DefaultTextBinder();
            for (int i = 0; i < tables.size(); i++) {
                TableGraph table = tables.get(i);
                table.prepare();
                binder.bind(table, textExtractor.extract(table.getPageIndex()));
                System.out.printf("Таблица %d: рёбер %d, ячеек %d, с объединениями %d%n",
                        i + 1, table.getEdges().size(),
                        table.getRectangles().size(), table.getMergeRectangles().size());
            }
            List<Path> xmlFiles = new XmlTableExporter().writeAll(tables, XML_DIR);
            xmlFiles.forEach(file -> System.out.printf("XML: %s%n", file));

            DefaultTextBlockBuilder blockBuilder = new DefaultTextBlockBuilder();
            PdfBoxImageExtractor imageExtractor = new PdfBoxImageExtractor();
            int blocks = 0;
            int images = 0;
            for (int page = 0; page < pdf.getNumberOfPages(); page++) {
                List<TableGraph> pageTables = new ArrayList<>();
                for (TableGraph table : tables) {
                    if (table.getPageIndex() == page) {
                        pageTables.add(table);
                    }
                }
                blocks += blockBuilder.build(page, textExtractor.extract(page), pageTables).size();
                images += imageExtractor.extract(pdf.getPage(page), page).size();
            }
            System.out.printf("Блоков текста вне таблиц: %d, картинок: %d%n", blocks, images);
        }
    }

    /** Детальный дамп сегментов страницы. Отключён: ранее выгружался в *.log / *.csv. */
    @SuppressWarnings("unused")
    private static void dumpSegments(int page, PageLines segments) {
        // dumpVerticalsToLog(page, segments.verticals());
        // dumpHorizontalsToLog(page, segments.horizontals());
        // dumpEdgeLengthsToCsv(page, segments);
    }
}

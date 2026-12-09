package converter.debug;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import converter.pdf.LineSegmentExtractor;
import converter.pdf.PageSegments;
import converter.table.TableCounter;
import converter.table.TableGraph;

import java.nio.file.Path;
import java.util.List;

/**
 * Отладочная утилита: печатает количество найденных линий и таблиц по страницам.
 *
 * Детальный дамп сегментов и метрик в *.log / *.csv отключён — при необходимости
 * раскомментируйте соответствующие вызовы в {@link #dumpSegments(int, PageSegments)}.
 *
 * Запуск: java -cp ... debug.converter.DebugMain [путь к PDF]
 */
public final class DebugMain {

    private static final Path DEFAULT_PDF = Path.of("tmp", "losss.pdf");

    private DebugMain() {
    }

    public static void main(String[] args) throws Exception {
        Path pdfPath = args.length > 0 ? Path.of(args[0]) : DEFAULT_PDF;
        try (PDDocument pdf = Loader.loadPDF(pdfPath.toFile())) {
            LineSegmentExtractor extractor = new LineSegmentExtractor();
            TableCounter counter = new TableCounter();
            List<TableGraph> tables = counter.findTables(pdf);

            for (int page = 0; page < pdf.getNumberOfPages(); page++) {
                PageSegments segments = extractor.extractSegments(pdf.getPage(page));
                System.out.printf("Страница %d: вертикалей %d, горизонталей %d%n",
                        page + 1, segments.verticals().size(), segments.horizontals().size());
                dumpSegments(page, segments);
            }
            System.out.printf("Таблиц найдено: %d%n", tables.size());
            for (int i = 0; i < tables.size(); i++) {
                TableGraph table = tables.get(i);
                table.prepare();
                System.out.printf("Таблица %d: рёбер %d, ячеек %d, с объединениями %d%n",
                        i + 1, table.getEdges().size(),
                        table.getRectangles().size(), table.getMergeRectangles().size());
            }
        }
    }

    /** Детальный дамп сегментов страницы. Отключён: ранее выгружался в *.log / *.csv. */
    @SuppressWarnings("unused")
    private static void dumpSegments(int page, PageSegments segments) {
        // dumpVerticalsToLog(page, segments.verticals());
        // dumpHorizontalsToLog(page, segments.horizontals());
        // dumpEdgeLengthsToCsv(page, segments);
    }
}

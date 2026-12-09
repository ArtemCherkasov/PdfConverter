package converter.pipeline;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import converter.pdf.LineSegmentExtractor;
import converter.pdf.PageSegments;
import converter.table.TableCounter;
import converter.table.TableGraph;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfTableConverterTest {

    @TempDir
    Path workDir;

    @Test
    void findsSingleTableInGeneratedPdf() throws IOException {
        Path pdf = writeTablePdf(workDir.resolve("table.pdf"));

        List<TableGraph> tables;
        try (PDDocument document = org.apache.pdfbox.Loader.loadPDF(pdf.toFile())) {
            tables = new TableCounter().findTables(document);
        }

        assertEquals(1, tables.size());
    }

    @Test
    void extractsRequestedNumberOfLineSegments() throws IOException {
        Path pdf = writeTablePdf(workDir.resolve("table.pdf"));

        try (PDDocument document = org.apache.pdfbox.Loader.loadPDF(pdf.toFile())) {
            PageSegments segments = new LineSegmentExtractor().extractSegments(document.getPage(0));
            assertEquals(3, segments.verticals().size());
            assertEquals(3, segments.horizontals().size());
        }
    }

    @Test
    void convertsPdfToDocx() throws IOException {
        Path pdf = writeTablePdf(workDir.resolve("table.pdf"));

        ConversionResult result = new PdfTableConverter().convert(pdf, workDir);

        assertEquals(1, result.tableCount());
        assertTrue(Files.exists(result.docx()));
        // Выгрузка SVG временно отключена.
        assertTrue(result.svgFiles().isEmpty());
        try (Stream<Path> files = Files.list(workDir)) {
            assertTrue(files.noneMatch(path -> path.toString().endsWith(".svg")));
        }

        try (InputStream in = Files.newInputStream(result.docx());
             XWPFDocument document = new XWPFDocument(in)) {
            assertEquals(1, document.getTables().size());
            assertEquals(2, document.getTables().get(0).getRows().size());
            assertEquals(2, document.getTables().get(0).getRow(0).getTableCells().size());
        }
    }

    /** Рисует в PDF сетку 2×2 из линий. */
    private static Path writeTablePdf(Path target) throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                stream.setLineWidth(1f);
                for (float x : new float[]{50, 250, 450}) {
                    stream.moveTo(x, 700);
                    stream.lineTo(x, 600);
                }
                for (float y : new float[]{700, 650, 600}) {
                    stream.moveTo(50, y);
                    stream.lineTo(450, y);
                }
                stream.stroke();
            }
            document.save(target.toFile());
        }
        return target;
    }
}

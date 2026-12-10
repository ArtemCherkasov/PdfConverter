package converter.application;

import converter.adapters.docx.DocxExporter;
import converter.adapters.pdfbox.PdfBoxDocumentReaderFactory;
import converter.adapters.pdfbox.PdfBoxLineSegmentExtractor;
import converter.adapters.xml.XmlTableExporter;
import converter.application.service.DefaultTableDetector;
import converter.application.service.DefaultTextBinder;
import converter.application.service.DefaultTextBlockBuilder;
import converter.domain.geometry.PageLines;
import converter.domain.image.PageImage;
import converter.domain.table.TableCell;
import converter.domain.table.TableGraph;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.util.Matrix;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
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

class ConversionPipelineIntegrationTest {

    @TempDir
    Path workDir;

    @Test
    void findsSingleTableInGeneratedPdf() throws IOException {
        Path pdf = writeTablePdf(workDir.resolve("table.pdf"));

        List<TableGraph> tables;
        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            PageLines lines = new PdfBoxLineSegmentExtractor().extractSegments(document.getPage(0));
            tables = new DefaultTableDetector().detect(0, lines);
        }

        assertEquals(1, tables.size());
    }

    @Test
    void extractsRequestedNumberOfLineSegments() throws IOException {
        Path pdf = writeTablePdf(workDir.resolve("table.pdf"));

        try (PDDocument document = Loader.loadPDF(pdf.toFile())) {
            PageLines lines = new PdfBoxLineSegmentExtractor().extractSegments(document.getPage(0));
            assertEquals(3, lines.verticals().size());
            assertEquals(3, lines.horizontals().size());
        }
    }

    @Test
    void convertsPdfToDocx() throws IOException {
        Path pdf = writeTablePdf(workDir.resolve("table.pdf"));

        ConversionResult result = convert(pdf);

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

    @Test
    void fillsCellTextFromPdfContent() throws IOException {
        Path pdf = writeTablePdfWithText(workDir.resolve("table.pdf"));

        ConversionResult result = convert(pdf);

        TableGraph table = result.tables().get(0);
        String text = table.getMergeRectangles().stream()
                .flatMap(cell -> cell.getText().stream())
                .reduce("", (a, b) -> a + b);
        assertTrue(text.contains("Alpha"), "Найден текст ячеек: " + text);
    }

    @Test
    void extractsRotatedTextWithOrientation() throws IOException {
        Path pdf = writeTablePdfWithRotatedText(workDir.resolve("rotated.pdf"));

        ConversionResult result = convert(pdf);

        TableCell cell = result.tables().get(0).getMergeRectangles().stream()
                .filter(candidate -> candidate.getRow() == 1 && candidate.getCol() == 0)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Нет ячейки 1/0"));
        assertEquals(List.of("Alpha"), cell.getText());
        assertEquals(90, cell.getTextOrientation());
    }

    @Test
    void extractsTextOutsideTables() throws IOException {
        Path pdf = writeTablePdfWithOutsideText(workDir.resolve("outside.pdf"));

        ConversionResult result = convert(pdf);

        assertTrue(result.textBlocks().stream()
                .anyMatch(block -> block.getText().get(0).contains("Outside")),
                "Найдены блоки: " + result.textBlocks());
    }

    @Test
    void extractsTextColorFromPdf() throws IOException {
        Path pdf = writeTablePdfWithRedText(workDir.resolve("red.pdf"));

        ConversionResult result = convert(pdf);

        TableCell cell = result.tables().get(0).getMergeRectangles().stream()
                .filter(candidate -> "Alpha".equals(String.join("", candidate.getText())))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Нет ячейки с Alpha"));
        assertEquals("FF0000", cell.getTextStyle().color());
    }

    @Test
    void extractsImagesWithPositionAndSize() throws IOException {
        Path pdf = writeTablePdfWithImage(workDir.resolve("image.pdf"));

        ConversionResult result = convert(pdf);

        assertEquals(1, result.images().size());
        PageImage image = result.images().get(0);
        assertEquals(60f, image.left(), 0.5f);
        assertEquals(20f, image.width(), 0.5f);
        assertEquals(10f, image.height(), 0.5f);
        assertTrue(image.png().length > 0);
    }

    @Test
    void ignoresClippingRectangleAsTable() throws IOException {
        Path pdf = writeClippedPdf(workDir.resolve("clip.pdf"));

        ConversionResult result = convert(pdf);

        assertTrue(result.tables().isEmpty(), "Путь отсечения не должен считаться таблицей");
        assertTrue(result.textBlocks().stream()
                .anyMatch(block -> block.getText().get(0).contains("Clipped")),
                "Текст внутри области отсечения: " + result.textBlocks());
    }

    @Test
    void dumpsXmlForEachTable() throws IOException {
        Path pdf = writeTablePdfWithText(workDir.resolve("table.pdf"));

        convert(pdf);

        Path xml = workDir.resolve("table_1.xml");
        assertTrue(Files.exists(xml));
        String content = Files.readString(xml);
        assertTrue(content.contains("<table page=\"1\""));
        assertTrue(content.contains("<cell "));
        assertTrue(content.contains("<line>Alpha</line>"));
    }

    private ConversionResult convert(Path pdf) throws IOException {
        ConversionPipeline pipeline = new ConversionPipeline(
                new PdfBoxDocumentReaderFactory(),
                new DefaultTableDetector(),
                new DefaultTextBinder(),
                new DefaultTextBlockBuilder());
        return pipeline.convert(new ConversionConfig(pdf, workDir,
                List.of(new DocxExporter(), new XmlTableExporter())));
    }

    /** Прямоугольник используется только как путь отсечения, а не как рамка таблицы. */
    private static Path writeClippedPdf(Path target) throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                stream.addRect(50, 500, 300, 150);
                stream.clip();
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                stream.newLineAtOffset(60, 600);
                stream.showText("Clipped text");
                stream.endText();
            }
            document.save(target.toFile());
        }
        return target;
    }

    /** Рисует сетку 2×2 и текст под таблицей (вне её). */
    private static Path writeTablePdfWithOutsideText(Path target) throws IOException {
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
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                stream.newLineAtOffset(60, 500);
                stream.showText("Outside text");
                stream.endText();
            }
            document.save(target.toFile());
        }
        return target;
    }

    /** Сетка 2×2 и красный текст в верхней левой ячейке. */
    private static Path writeTablePdfWithRedText(Path target) throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                drawGrid(stream);
                stream.beginText();
                stream.setNonStrokingColor(java.awt.Color.RED);
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                stream.newLineAtOffset(70, 685);
                stream.showText("Alpha");
                stream.endText();
            }
            document.save(target.toFile());
        }
        return target;
    }

    /** Сетка 2×2 и картинка под таблицей. */
    private static Path writeTablePdfWithImage(Path target) throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                drawGrid(stream);
                java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(
                        8, 8, java.awt.image.BufferedImage.TYPE_INT_RGB);
                org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject pdImage =
                        org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory
                                .createFromImage(document, image);
                stream.drawImage(pdImage, 60, 500, 20, 10);
            }
            document.save(target.toFile());
        }
        return target;
    }

    private static void drawGrid(PDPageContentStream stream) throws IOException {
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

    /** Рисует в PDF сетку 2×2 из линий. */
    private static Path writeTablePdf(Path target) throws IOException {
        return writeTablePdf(target, false);
    }

    /** Рисует сетку 2×2 и, если нужно, текст в верхней левой ячейке. */
    private static Path writeTablePdfWithText(Path target) throws IOException {
        return writeTablePdf(target, true);
    }

    private static Path writeTablePdf(Path target, boolean withText) throws IOException {
        return writeTablePdf(target, withText ? "Alpha" : null, 0.0);
    }

    /** Рисует сетку 2×2 и повёрнутый на 90° против часовой стрелки текст в нижней левой ячейке. */
    private static Path writeTablePdfWithRotatedText(Path target) throws IOException {
        return writeTablePdf(target, "Alpha", Math.PI / 2);
    }

    private static Path writeTablePdf(Path target, String text, double rotation) throws IOException {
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
                if (text != null) {
                    stream.beginText();
                    stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    if (rotation == 0) {
                        stream.newLineAtOffset(70, 685);
                    } else {
                        stream.setTextMatrix(Matrix.getRotateInstance(rotation, 70, 615));
                    }
                    stream.showText(text);
                    stream.endText();
                }
            }
            document.save(target.toFile());
        }
        return target;
    }
}

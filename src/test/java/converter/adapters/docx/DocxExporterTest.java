package converter.adapters.docx;

import converter.application.service.DefaultTextBinder;
import converter.domain.geometry.PageGeometry;
import converter.domain.image.PageImage;
import converter.domain.page.DocumentContent;
import converter.domain.table.TableGraph;
import converter.domain.text.Numbering;
import converter.domain.text.TextAlignment;
import converter.domain.text.TextBlock;
import converter.domain.text.TextFragment;
import converter.domain.text.TextLine;
import converter.domain.text.TextSegment;
import converter.domain.text.TextSegment;
import converter.domain.text.TextStyle;
import converter.testsupport.TableFixtures;
import org.apache.poi.util.Units;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFHyperlinkRun;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.wordprocessingDrawing.CTAnchor;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTFramePr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblPPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STHAnchor;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STHeightRule;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STLineSpacingRule;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STMerge;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STPageOrientation;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTblLayoutType;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTblWidth;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTextDirection;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STVAnchor;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocxExporterTest {

    @Test
    void writesTableWithoutMerges() throws IOException {
        XWPFDocument document = export(graph(true));

        assertEquals(1, document.getTables().size());
        XWPFTable table = document.getTables().get(0);
        assertEquals(2, table.getRows().size());
        assertEquals(2, table.getRow(0).getTableCells().size());
        assertEquals(2, table.getRow(1).getTableCells().size());
    }

    @Test
    void writesMergedRowAsSingleCell() throws IOException {
        XWPFDocument document = export(graph(false));

        XWPFTable table = document.getTables().get(0);
        assertEquals(1, table.getRow(0).getTableCells().size());
        assertEquals(2, table.getRow(1).getTableCells().size());
    }

    @Test
    void writesOneTablePerGraph() throws IOException {
        XWPFDocument document = export(graph(true), graph(false));

        assertEquals(2, document.getTables().size());
    }

    @Test
    void writesCellTextAsSeparateParagraphs() throws IOException {
        TableGraph graph = graph(true);
        new DefaultTextBinder().bind(graph, List.of(
                chunk("Hello", 2, 1, 8, 3),
                chunk("world", 2, 4, 8, 6)));

        XWPFDocument document = export(graph);

        XWPFTableCell cell = document.getTables().get(0).getRow(0).getCell(0);
        assertEquals(List.of("Hello", "world"), paragraphTexts(cell));
    }

    @Test
    void writesRotatedTextDirection() throws IOException {
        TableGraph graph = graph(true);
        new DefaultTextBinder().bind(graph, List.of(new TextFragment("vertical", 90, 4, 12, 6, 18)));

        XWPFDocument document = export(graph);

        STTextDirection.Enum direction = document.getTables().get(0).getRow(1).getCell(0)
                .getCTTc().getTcPr().getTextDirection().getVal();
        assertEquals(STTextDirection.BT_LR, direction);
    }

    @Test
    void writesLandscapePageForLandscapeSource() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DocxExporter().write(out, document(
                List.of(new PageGeometry(842, 595)), List.of(graph(true)), List.of(), List.of()));

        XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(out.toByteArray()));
        CTSectPr section = document.getDocument().getBody().getSectPr();
        assertNotNull(section);
        assertEquals(STPageOrientation.LANDSCAPE, section.getPgSz().getOrient());
    }

    @Test
    void writesSectionPerSourcePage() throws IOException {
        TableGraph first = graph(true);
        first.setPageIndex(0);
        TableGraph third = graph(false);
        third.setPageIndex(2);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DocxExporter().write(out, document(List.of(
                new PageGeometry(595, 842), new PageGeometry(595, 842),
                new PageGeometry(842, 595)), List.of(first, third), List.of(), List.of()));

        XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(out.toByteArray()));
        long sectionBreaks = document.getParagraphs().stream()
                .filter(DocxExporterTest::hasSectionBreak)
                .count();
        assertEquals(2, sectionBreaks); // страницы 1 и 2 завершаются разрывом секции
        assertTrue(document.getDocument().getBody().isSetSectPr());
        // последняя секция — ландшафтная, как третья страница PDF
        assertEquals(STPageOrientation.LANDSCAPE,
                document.getDocument().getBody().getSectPr().getPgSz().getOrient());
    }

    @Test
    void writesRightAlignedSegmentAgainstColumnEdge() throws IOException {
        TextStyle style = TextStyle.DEFAULT;
        TextLine line = new TextLine("Label 10", style, 0, 10, 20, 140, 30, List.of(
                new TextSegment("Label", 10, 20, 40, 30, TextAlignment.LEFT),
                new TextSegment("10", 100, 20, 140, 30, TextAlignment.RIGHT)));
        TextBlock block = new TextBlock(0, 10, 20, 140, 30, 0, List.of(line), style);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DocxExporter().write(out, document(
                List.of(new PageGeometry(595, 842)), List.of(), List.of(block), List.of()));

        XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(out.toByteArray()));
        XWPFParagraph amount = paragraph(document, "10");
        assertEquals(ParagraphAlignment.RIGHT, amount.getAlignment());
        CTFramePr frame = amount.getCTP().getPPr().getFramePr();
        assertEquals(840, twips(frame.getW()));   // (40 pt + 2 pt) * 20
        assertEquals(1960, twips(frame.getX()));  // 140 pt * 20 - 840

        XWPFParagraph label = paragraph(document, "Label");
        assertEquals(ParagraphAlignment.LEFT, label.getAlignment());
        assertEquals(200, twips(label.getCTP().getPPr().getFramePr().getX()));
    }

    @Test
    void writesTextBlockWithStyle() throws IOException {
        TextStyle style = new TextStyle("Arial", 14f, true, false);
        TextBlock block = new TextBlock(0, 20, 30, 100, 44, 0,
                List.of(new TextLine("Title", style, 0, 20, 30, 100, 44)), style);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DocxExporter().write(out, document(
                List.of(new PageGeometry(595, 842)), List.of(), List.of(block), List.of()));

        XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(out.toByteArray()));
        XWPFParagraph paragraph = document.getParagraphs().stream()
                .filter(item -> "Title".equals(item.getText()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Нет абзаца Title"));
        XWPFRun run = paragraph.getRuns().get(0);
        assertEquals("Arial", run.getFontFamily());
        assertEquals(14.0, run.getFontSizeAsDouble(), 0.1);
        assertTrue(run.isBold());
    }

    @Test
    void writesTextBlocksInReadingOrderFromModel() throws IOException {
        // Колонки читаются последовательно, поэтому порядок модели не совпадает с Y.
        TextStyle style = TextStyle.DEFAULT;
        TextBlock lower = new TextBlock(0, 10, 100, 100, 120, 0,
                List.of(new TextLine("Первая колонка", style, 0, 10, 100, 100, 120)), style);
        TextBlock upper = new TextBlock(0, 10, 20, 100, 40, 0,
                List.of(new TextLine("Вторая колонка", style, 0, 10, 20, 100, 40)), style);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DocxExporter().write(out, document(
                List.of(new PageGeometry(595, 842)), List.of(), List.of(lower, upper), List.of()));

        XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(out.toByteArray()));
        List<String> texts = document.getParagraphs().stream()
                .map(XWPFParagraph::getText)
                .filter(text -> !text.isEmpty())
                .toList();
        assertEquals(List.of("Первая колонка", "Вторая колонка"), texts);
    }

    @Test
    void writesLinkedSegmentAsHyperlink() throws IOException {
        TextStyle style = TextStyle.DEFAULT;
        TextSegment segment = new TextSegment("https://www.rgs.ru/pravila", 10, 20, 120, 30,
                TextAlignment.LEFT, "https://www.rgs.ru/pravila");
        TextLine line = new TextLine("https://www.rgs.ru/pravila", style, 0, 10, 20, 120, 30,
                List.of(segment));
        TextBlock block = new TextBlock(0, 10, 20, 120, 30, 0, List.of(line), style);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DocxExporter().write(out, document(
                List.of(new PageGeometry(595, 842)), List.of(), List.of(block), List.of()));

        XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(out.toByteArray()));
        XWPFParagraph paragraph = paragraph(document, "https://www.rgs.ru/pravila");
        assertEquals(1, paragraph.getCTP().sizeOfHyperlinkArray());
        XWPFHyperlinkRun run = (XWPFHyperlinkRun) paragraph.getIRuns().get(0);
        assertEquals("https://www.rgs.ru/pravila", run.getHyperlink(document).getURL());
    }

    @Test
    void writesLinkedCellTextAsHyperlink() throws IOException {
        TableGraph graph = graph(true);
        new DefaultTextBinder().bind(graph, List.of(chunk("test@test.ru", 2, 1, 8, 3)));

        XWPFDocument document = export(graph);

        XWPFTableCell cell = document.getTables().get(0).getRow(0).getCell(0);
        XWPFParagraph paragraph = cell.getParagraphs().get(0);
        assertEquals(1, paragraph.getCTP().sizeOfHyperlinkArray());
        XWPFHyperlinkRun run = (XWPFHyperlinkRun) paragraph.getIRuns().get(0);
        assertEquals("mailto:test@test.ru", run.getHyperlink(document).getURL());
    }

    @Test
    void writesHeaderAndFooterFromPageDecor() throws IOException {
        TextStyle style = TextStyle.DEFAULT;
        TextBlock header = new TextBlock(0, 0, 0, 200, 10, 0, List.of(
                new TextLine("-*- Demonstration Powered by HP Exstream 12/02/2026, "
                        + "Version 9.0.105 64-bit (DBCS) -*-", style, 0, 0, 0, 200, 10)), style);
        TextBlock footer = new TextBlock(0, 0, 820, 200, 830, 0, List.of(
                new TextLine("Страница 1 из 4", style, 0, 0, 820, 200, 830)), style);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DocxExporter().write(out, document(List.of(new PageGeometry(595, 842)),
                List.of(), List.of(header, footer), List.of()));

        XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(out.toByteArray()));
        assertEquals(1, document.getHeaderList().size());
        assertEquals(1, document.getFooterList().size());
        assertTrue(document.getHeaderList().get(0).getText().contains("Demonstration"));
        assertTrue(document.getFooterList().get(0).getText().contains("Страница 1 из 4"));
        assertTrue(document.getParagraphs().stream()
                .noneMatch(paragraph -> paragraph.getText().contains("Demonstration")));
    }

    @Test
    void writesNumberedBlockAsNumPr() throws IOException {
        TextStyle style = TextStyle.DEFAULT;
        TextBlock block = new TextBlock(0, 10, 20, 120, 30, 0, List.of(
                new TextLine("Договор страхования", style, 0, 10, 20, 120, 30,
                        List.of(new TextSegment("Договор страхования", 10, 20, 120, 30)),
                        Numbering.decimal(List.of(4, 1)))), style);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DocxExporter().write(out, document(List.of(new PageGeometry(595, 842)),
                List.of(), List.of(block), List.of()));

        XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(out.toByteArray()));
        XWPFParagraph paragraph = paragraph(document, "Договор страхования");
        assertNotNull(paragraph.getCTP().getPPr());
        assertNotNull(paragraph.getCTP().getPPr().getNumPr());
        assertEquals(1, paragraph.getCTP().getPPr().getNumPr().getIlvl().getVal().intValue());
        assertNotNull(document.getNumbering());
        assertNotNull(document.getNumbering()
                .getNum(paragraph.getCTP().getPPr().getNumPr().getNumId().getVal()));
    }

    @Test
    void writesTableSizeAndRowHeightsFromPdfGrid() throws IOException {
        XWPFDocument document = export(graph(true));

        XWPFTable table = document.getTables().get(0);
        assertEquals(STTblWidth.DXA, table.getCTTbl().getTblPr().getTblW().getType());
        assertEquals(400, twips(table.getCTTbl().getTblPr().getTblW().getW()));
        assertEquals(STTblLayoutType.FIXED, table.getCTTbl().getTblPr().getTblLayout().getType());
        assertEquals(200, twips(table.getCTTbl().getTblGrid().getGridColArray(0).getW()));
        assertEquals(200, twips(table.getCTTbl().getTblGrid().getGridColArray(1).getW()));
        assertEquals(200, twips(table.getRow(0).getCtRow().getTrPr().getTrHeightArray(0).getVal()));
        assertEquals(STHeightRule.EXACT,
                table.getRow(0).getCtRow().getTrPr().getTrHeightArray(0).getHRule());
    }

    @Test
    void writesFixedLayoutAndCellWidthsForEveryCell() throws IOException {
        XWPFDocument document = export(graph(true));

        XWPFTable table = document.getTables().get(0);
        assertEquals(400, twips(table.getCTTbl().getTblPr().getTblW().getW()));
        for (XWPFTableRow row : table.getRows()) {
            int total = 0;
            for (XWPFTableCell cell : row.getTableCells()) {
                assertEquals(STTblWidth.DXA, cell.getCTTc().getTcPr().getTcW().getType());
                total += cellWidth(cell);
            }
            assertEquals(400, total);
        }
    }

    @Test
    void writesSpannedWidthOnMergedCells() throws IOException {
        XWPFDocument document = export(graph(false));

        XWPFTable table = document.getTables().get(0);
        XWPFTableCell merged = table.getRow(0).getCell(0);
        assertEquals(2, merged.getCTTc().getTcPr().getGridSpan().getVal().intValue());
        assertEquals(400, cellWidth(merged));
        assertEquals(200, cellWidth(table.getRow(1).getCell(0)));
        assertEquals(200, cellWidth(table.getRow(1).getCell(1)));
    }

    @Test
    void writesWidthOnVerticallyMergedRows() throws IOException {
        TableGraph graph = TableFixtures.mergedLeftColumn();
        graph.prepare();

        XWPFDocument document = export(graph);

        XWPFTable table = document.getTables().get(0);
        assertEquals(STMerge.RESTART,
                table.getRow(0).getCell(0).getCTTc().getTcPr().getVMerge().getVal());
        assertEquals(STMerge.CONTINUE,
                table.getRow(1).getCell(0).getCTTc().getTcPr().getVMerge().getVal());
        assertEquals(200, cellWidth(table.getRow(0).getCell(0)));
        assertEquals(200, cellWidth(table.getRow(1).getCell(0)));
    }

    @Test
    void disablesCellTextWrapping() throws IOException {
        XWPFDocument document = export(graph(true));

        for (XWPFTableRow row : document.getTables().get(0).getRows()) {
            for (XWPFTableCell cell : row.getTableCells()) {
                assertTrue(cell.getCTTc().getTcPr().isSetNoWrap(),
                        "В ячейке должен быть запрет переноса: строки уже разбиты по PDF");
            }
        }
    }

    @Test
    void writesZeroCellMarginsToKeepColumnGrid() throws IOException {
        XWPFDocument document = export(graph(true));

        var margins = document.getTables().get(0).getCTTbl().getTblPr().getTblCellMar();
        assertEquals(0, twips(margins.getLeft().getW()));
        assertEquals(0, twips(margins.getRight().getW()));
        assertEquals(0, twips(margins.getTop().getW()));
        assertEquals(0, twips(margins.getBottom().getW()));
        assertEquals(STTblWidth.DXA, margins.getLeft().getType());
    }

    @Test
    void indentsLeftAlignedCellTextByPdfInset() throws IOException {
        TableGraph graph = graph(true);
        new DefaultTextBinder().bind(graph, List.of(chunk("Hello", 1, 0, 4, 3)));

        XWPFDocument document = export(graph);

        XWPFParagraph paragraph = document.getTables().get(0).getRow(0).getCell(0)
                .getParagraphs().get(0);
        assertEquals(ParagraphAlignment.LEFT, paragraph.getAlignment());
        assertEquals(20, paragraph.getIndentationLeft());
    }

    @Test
    void writesAutoLineSpacingInCells() throws IOException {
        TableGraph graph = graph(true);
        new DefaultTextBinder().bind(graph, List.of(chunk("Hello", 2, 1, 8, 3)));

        XWPFDocument document = export(graph);

        XWPFTableCell cell = document.getTables().get(0).getRow(0).getCell(0);
        assertEquals(STLineSpacingRule.AUTO,
                cell.getParagraphs().get(0).getCTP().getPPr().getSpacing().getLineRule());
    }

    @Test
    void writesThinParagraphInEmptyCells() throws IOException {
        XWPFDocument document = export(graph(true));

        XWPFTableCell cell = document.getTables().get(0).getRow(0).getCell(0);
        var spacing = cell.getParagraphs().get(0).getCTP().getPPr().getSpacing();
        assertEquals(STLineSpacingRule.EXACT, spacing.getLineRule());
        assertEquals(20, twips(spacing.getLine()));
    }

    @Test
    void keepsFractionalFontSizeInHalfPoints() throws IOException {
        TableGraph graph = graph(true);
        TextStyle style = new TextStyle("Arial", 9.6f, false, false);
        new DefaultTextBinder().bind(graph, List.of(new TextFragment("text", 0,
                2, 1, 8, 3, style)));

        XWPFDocument document = export(graph);

        XWPFTableCell cell = document.getTables().get(0).getRow(0).getCell(0);
        assertEquals(9.5, cell.getParagraphs().get(0).getRuns().get(0)
                .getFontSizeAsDouble(), 0.01);
    }

    @Test
    void writesTabStopsForMultiColumnCellLine() throws IOException {
        TableGraph graph = graph(true);
        new DefaultTextBinder().bind(graph, List.of(
                chunk("Left", 0.5f, 1, 2f, 3),
                chunk("Right", 9f, 1, 9.8f, 3)));

        XWPFDocument document = export(graph);

        XWPFTableCell cell = document.getTables().get(0).getRow(0).getCell(0);
        var tabs = cell.getParagraphs().get(0).getCTP().getPPr().getTabs();
        assertNotNull(tabs);
        assertTrue(tabs.sizeOfTabArray() >= 1);
    }

    @Test
    void scalesTextToPdfLineWidth() throws IOException {
        TextStyle style = new TextStyle("Arial", 10f, false, false);
        TextSegment segment = new TextSegment("WWWWWWWW", 10, 20, 95, 30, TextAlignment.LEFT);
        TextLine line = new TextLine("WWWWWWWW", style, 0, 10, 20, 95, 30, List.of(segment));
        TextBlock block = new TextBlock(0, 10, 20, 95, 30, 0, List.of(line), style);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DocxExporter().write(out, document(
                List.of(new PageGeometry(595, 842)), List.of(), List.of(block), List.of()));

        XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(out.toByteArray()));
        XWPFRun run = paragraph(document, "WWWWWWWW").getRuns().get(0);
        assertNotNull(run.getCTR().getRPr());
        assertEquals(1, run.getCTR().getRPr().sizeOfWArray());
        assertTrue(((Number) run.getCTR().getRPr().getWArray(0).getVal()).intValue() > 100);
    }

    private static int cellWidth(XWPFTableCell cell) {
        return twips(cell.getCTTc().getTcPr().getTcW().getW());
    }

    private static int twips(Object value) {
        return ((java.math.BigInteger) value).intValue();
    }

    @Test
    void writesCenteredCellText() throws IOException {
        TableGraph graph = graph(true);
        new DefaultTextBinder().bind(graph, List.of(chunk("mid", 3, 3, 7, 5)));

        XWPFDocument document = export(graph);

        XWPFTableCell cell = document.getTables().get(0).getRow(0).getCell(0);
        assertEquals(ParagraphAlignment.CENTER, cell.getParagraphs().get(0).getAlignment());
        assertEquals(10.0, cell.getParagraphs().get(0).getRuns().get(0)
                .getFontSizeAsDouble(), 0.1);
    }

    @Test
    void positionsTableAbsolutelyOnPage() throws IOException {
        XWPFDocument document = export(graph(true));

        CTTblPPr position = document.getTables().get(0).getCTTbl().getTblPr().getTblpPr();
        assertEquals(STVAnchor.PAGE, position.getVertAnchor());
        assertEquals(STHAnchor.PAGE, position.getHorzAnchor());
        assertEquals(0, twips(position.getTblpX()));
        assertEquals(0, twips(position.getTblpY()));
    }

    @Test
    void positionsTextLinesAbsolutelyOnPage() throws IOException {
        TextStyle style = new TextStyle("Arial", 10f, false, false);
        TextBlock block = new TextBlock(0, 20, 30, 100, 40, 0,
                List.of(new TextLine("Line", style, 0, 20, 30, 60, 40)), style);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DocxExporter().write(out, document(
                List.of(new PageGeometry(595, 842)), List.of(), List.of(block), List.of()));

        XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(out.toByteArray()));
        XWPFParagraph paragraph = document.getParagraphs().stream()
                .filter(item -> "Line".equals(item.getText()))
                .findFirst()
                .orElseThrow();
        CTFramePr frame = paragraph.getCTP().getPPr().getFramePr();
        assertEquals(STVAnchor.PAGE, frame.getVAnchor());
        assertEquals(STHAnchor.PAGE, frame.getHAnchor());
        assertEquals(400, twips(frame.getX()));   // 20 pt * 20
        assertEquals(600, twips(frame.getY()));   // 30 pt * 20
    }

    @Test
    void writesNilBordersWherePdfHasNoLines() throws IOException {
        TableGraph graph = new TableGraph();
        graph.addEdge(0, 0, 20, 0);
        graph.addEdge(0, 10, 20, 10);
        graph.addEdge(0, 20, 10, 20);
        graph.addEdge(0, 0, 0, 20);
        graph.addEdge(10, 0, 10, 20);
        graph.addEdge(20, 0, 20, 20);
        graph.prepare();

        XWPFDocument document = export(graph);

        XWPFTableCell right = document.getTables().get(0).getRow(1).getCell(1);
        assertEquals(STBorder.NIL, right.getCTTc().getTcPr().getTcBorders().getBottom().getVal());
        assertEquals(STBorder.SINGLE, right.getCTTc().getTcPr().getTcBorders().getTop().getVal());
    }

    @Test
    void writesTextColor() throws IOException {
        TextStyle style = new TextStyle("Arial", 10f, false, false, "FF0000");
        TextBlock block = new TextBlock(0, 20, 30, 100, 44, 0,
                List.of(new TextLine("Red", style, 0, 20, 30, 60, 44)), style);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DocxExporter().write(out, document(
                List.of(new PageGeometry(595, 842)), List.of(), List.of(block), List.of()));

        XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(out.toByteArray()));
        XWPFRun run = document.getParagraphs().stream()
                .filter(item -> "Red".equals(item.getText()))
                .findFirst()
                .orElseThrow()
                .getRuns().get(0);
        assertEquals("FF0000", run.getColor());
    }

    @Test
    void writesImageAtItsPdfPosition() throws IOException {
        BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DocxExporter().write(out, document(List.of(new PageGeometry(595, 842)),
                List.of(), List.of(),
                List.of(new PageImage(0, png.toByteArray(), 20, 30, 50, 40))));

        XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(out.toByteArray()));
        XWPFRun run = document.getParagraphs().stream()
                .filter(paragraph -> !paragraph.getRuns().isEmpty())
                .findFirst()
                .orElseThrow()
                .getRuns().get(0);
        assertEquals(1, run.getEmbeddedPictures().size());

        CTAnchor anchor = run.getCTR().getDrawingArray(0).getAnchorArray(0);
        assertTrue(anchor.getBehindDoc());
        assertEquals(Units.toEMU(20), anchor.getPositionH().getPosOffset());
        assertEquals(Units.toEMU(30), anchor.getPositionV().getPosOffset());
        assertEquals(Units.toEMU(50), anchor.getExtent().getCx());
        assertEquals(Units.toEMU(40), anchor.getExtent().getCy());
    }

    private static DocumentContent document(List<PageGeometry> layouts, List<TableGraph> tables,
                                            List<TextBlock> blocks, List<PageImage> images) {
        return DocumentContent.fromFlat(Path.of("test.pdf"), layouts, tables, blocks, images);
    }

    private static XWPFParagraph paragraph(XWPFDocument document, String text) {
        return document.getParagraphs().stream()
                .filter(item -> text.equals(item.getText()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Нет абзаца " + text));
    }

    private static boolean hasSectionBreak(XWPFParagraph paragraph) {
        return paragraph.getCTP().isSetPPr() && paragraph.getCTP().getPPr().isSetSectPr();
    }

    private static List<String> paragraphTexts(XWPFTableCell cell) {
        return cell.getParagraphs().stream().map(XWPFParagraph::getText).toList();
    }

    private static TextFragment chunk(String text, float left, float top, float right, float bottom) {
        return new TextFragment(text, 0, left, top, right, bottom);
    }

    private static XWPFDocument export(TableGraph... graphs) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DocxExporter().write(out, document(List.of(), List.of(graphs), List.of(), List.of()));
        return new XWPFDocument(new ByteArrayInputStream(out.toByteArray()));
    }

    /** Сетка 2×2; при merged == false в верхнем ряду нет вертикального разделителя. */
    private static TableGraph graph(boolean merged) {
        TableGraph graph = new TableGraph();
        graph.addEdge(0, 0, 20, 0);
        graph.addEdge(0, 10, 20, 10);
        graph.addEdge(0, 20, 20, 20);
        graph.addEdge(0, 0, 0, 20);
        graph.addEdge(20, 0, 20, 20);
        if (merged) {
            graph.addEdge(10, 0, 10, 10);
        }
        graph.addEdge(10, 10, 10, 20);
        graph.prepare();
        return graph;
    }
}

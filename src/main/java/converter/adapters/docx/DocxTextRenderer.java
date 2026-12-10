package converter.adapters.docx;

import converter.domain.table.TableCell;
import converter.domain.text.TextAlignment;
import converter.domain.text.TextBlock;
import converter.domain.text.TextLine;
import converter.domain.text.TextSegment;
import converter.domain.text.TextStyle;
import org.apache.poi.xwpf.usermodel.LineSpacingRule;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTFramePr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTextDirection;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STHAnchor;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTextDirection;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STVAnchor;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STWrap;

import java.math.BigInteger;
import java.util.List;

/** Текст DOCX: абзацы-рамки вне таблиц и содержимое ячеек. */
final class DocxTextRenderer {

    private DocxTextRenderer() {
    }

    /** Пустой абзац минимальной высоты: разделитель между соседними таблицами. */
    static void addThinParagraph(XWPFDocument document) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setSpacingBefore(0);
        paragraph.setSpacingAfter(0);
        paragraph.setSpacingBetween(DocxUnits.MIN_LINE_HEIGHT, LineSpacingRule.EXACT);
    }

    /**
     * Абзацы текста вне таблиц: каждая колонка строки — абзац-рамка, привязанный
     * к координатам страницы (поэтому строки не влияют на поток и не плывут).
     * Право-выровненные колонки получают ширину рамки, равную их области в PDF,
     * чтобы сумма держалась за правый край даже при отличиях метрик шрифта.
     */
    static void addTextBlock(XWPFDocument document, TextBlock block) {
        for (TextLine line : block.getLines()) {
            TextStyle style = line.style() == null ? TextStyle.DEFAULT : line.style();
            List<TextSegment> segments = line.segments().isEmpty()
                    ? List.of(new TextSegment(line.text(), line.left(), line.top(),
                            line.right(), line.bottom(), TextAlignment.LEFT))
                    : line.segments();
            for (TextSegment segment : segments) {
                addTextSegment(document, segment, style);
            }
        }
    }

    private static void addTextSegment(XWPFDocument document, TextSegment segment, TextStyle style) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setSpacingBefore(0);
        paragraph.setSpacingAfter(0);
        paragraph.setSpacingBetween(style.fontSize() * 1.15f, LineSpacingRule.EXACT);
        paragraph.setIndentationLeft(0);
        paragraph.setAlignment(DocxStyleMapper.alignment(segment.alignment()));

        XWPFRun run = paragraph.createRun();
        DocxStyleMapper.applyStyle(run, style);
        run.setText(segment.text());

        var paragraphProperties = paragraph.getCTP().isSetPPr()
                ? paragraph.getCTP().getPPr()
                : paragraph.getCTP().addNewPPr();
        CTFramePr frame = paragraphProperties.isSetFramePr()
                ? paragraphProperties.getFramePr()
                : paragraphProperties.addNewFramePr();
        frame.setWrap(STWrap.NONE);
        frame.setHAnchor(STHAnchor.PAGE);
        frame.setVAnchor(STVAnchor.PAGE);
        if (segment.alignment() == TextAlignment.RIGHT) {
            int widthTwips = Math.max(1, DocxUnits.toTwips(
                    Math.max(1f, segment.right() - segment.left()) + 2f));
            int rightTwips = DocxUnits.toTwips(segment.right());
            frame.setW(BigInteger.valueOf(widthTwips));
            frame.setX(BigInteger.valueOf(Math.max(0, rightTwips - widthTwips)));
        } else {
            frame.setX(BigInteger.valueOf(Math.max(0, DocxUnits.toTwips(segment.left()))));
        }
        frame.setY(BigInteger.valueOf(Math.max(0, DocxUnits.toTwips(segment.top()))));
        frame.setHSpace(BigInteger.ZERO);
        frame.setVSpace(BigInteger.ZERO);
        frame.setAnchorLock(true);
    }

    /** Переносит строки текста, начертание, поворот и выравнивание в ячейку DOCX. */
    static void fillCell(XWPFTableCell cell, TableCell block) {
        cell.setVerticalAlignment(DocxStyleMapper.verticalAlignment(block.getVerticalAlignment()));

        TextStyle style = block.getTextStyle() == null ? TextStyle.DEFAULT : block.getTextStyle();
        STTextDirection.Enum direction = DocxStyleMapper.textDirection(block.getTextOrientation());
        if (direction != null) {
            CTTcPr properties = cell.getCTTc().isSetTcPr()
                    ? cell.getCTTc().getTcPr()
                    : cell.getCTTc().addNewTcPr();
            CTTextDirection textDirection = properties.isSetTextDirection()
                    ? properties.getTextDirection()
                    : properties.addNewTextDirection();
            textDirection.setVal(direction);
        }

        List<String> lines = block.getText();
        if (lines.isEmpty()) {
            return;
        }

        while (cell.getParagraphs().size() > 0) {
            cell.removeParagraph(0);
        }
        ParagraphAlignment alignment = DocxStyleMapper.alignment(block.getTextAlignment());
        for (String line : lines) {
            XWPFParagraph paragraph = cell.addParagraph();
            paragraph.setSpacingBefore(0);
            paragraph.setSpacingAfter(0);
            paragraph.setSpacingBetween(style.fontSize() * 1.1f, LineSpacingRule.EXACT);
            paragraph.setAlignment(alignment);
            XWPFRun run = paragraph.createRun();
            DocxStyleMapper.applyStyle(run, style);
            run.setText(line);
        }
    }
}

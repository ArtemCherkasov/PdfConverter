package converter.adapters.docx;

import converter.domain.image.PageImage;
import converter.domain.page.DocumentContent;
import converter.domain.page.PageContent;
import converter.domain.page.PageDecor;
import converter.domain.text.TextBlock;
import converter.domain.text.TextLine;
import converter.domain.text.TextStyle;
import org.apache.poi.xwpf.model.XWPFHeaderFooterPolicy;
import org.apache.poi.xwpf.usermodel.LineSpacingRule;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFHeaderFooter;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STHdrFtr;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Собирает DOCX по модели документа: страницы документа повторяют страницы
 * исходника (количество и ориентация). Таблицы вставляются плавающими
 * ({@code tblpPr}) и привязаны к координатам страницы, текст вне таблиц —
 * абзацами-рамками ({@code framePr}) с теми же координатами, картинки — тоже
 * рамками с размером и позицией из PDF. Поэтому положение объектов не зависит
 * от высот соседних и содержимое не разъезжается на другие страницы.
 */
final class DocxDocumentWriter {

    void write(OutputStream out, DocumentContent content) throws IOException {
        try (XWPFDocument document = new XWPFDocument()) {
            List<PageContent> pages = content.pages();
            DocxImageRenderer imageRenderer = new DocxImageRenderer();
            DocxNumbering numbering = new DocxNumbering(document);
            for (int page = 0; page < pages.size(); page++) {
                addPage(document, pages.get(page), page == pages.size() - 1, imageRenderer,
                        numbering);
            }
            document.write(out);
        }
    }

    /** Одна страница DOCX: картинки, таблицы и абзацы своей страницы, затем разрыв секции. */
    private static void addPage(XWPFDocument document, PageContent page, boolean last,
                                DocxImageRenderer imageRenderer, DocxNumbering numbering) {
        // Картинки добавляем первыми — тогда текст и таблицы лягут поверх них.
        List<PageImage> orderedImages = new ArrayList<>(page.images());
        orderedImages.sort(Comparator.comparingDouble(PageImage::top)
                .thenComparingDouble(PageImage::left));
        for (PageImage image : orderedImages) {
            try {
                imageRenderer.addImage(document, image);
            } catch (RuntimeException exception) {
                // битая картинка не должна ломать страницу
            }
        }

        List<DocxPageItem> items = DocxPageComposer.items(page);
        boolean previousTable = false;
        for (DocxPageItem item : items) {
            try {
                if (item.table() != null) {
                    if (previousTable) {
                        // Две плавающие таблицы подряд Word может склеить.
                        DocxTextRenderer.addThinParagraph(document);
                    }
                    DocxTableRenderer.addTable(document, item.table(), numbering);
                    previousTable = true;
                } else {
                    DocxTextRenderer.addTextBlock(document, item.block(), numbering);
                    previousTable = false;
                }
            } catch (RuntimeException exception) {
                // Проблемный объект пропускаем, остальное размещаем дальше.
            }
        }

        XWPFParagraph end = document.createParagraph();
        end.setSpacingBefore(0);
        end.setSpacingAfter(0);
        end.setSpacingBetween(DocxUnits.MIN_LINE_HEIGHT, LineSpacingRule.EXACT);
        CTSectPr section;
        if (last) {
            section = DocxXmlHelper.bodySection(document);
        } else {
            var paragraphProperties = end.getCTP().isSetPPr()
                    ? end.getCTP().getPPr()
                    : end.getCTP().addNewPPr();
            section = paragraphProperties.addNewSectPr();
        }
        DocxPageLayoutWriter.applyPageLayout(section, page.geometry());
        addDecor(document, section, page.decor());
    }

    /**
     * Колонтитулы страницы пишутся в её секцию: строки шапки и подвала уже
     * вырезаны из тела модели, поэтому в основном тексте не дублируются.
     */
    private static void addDecor(XWPFDocument document, CTSectPr section, PageDecor decor) {
        if (decor == null || decor.isEmpty()) {
            return;
        }
        XWPFHeaderFooterPolicy policy = new XWPFHeaderFooterPolicy(document, section);
        if (!decor.header().isEmpty()) {
            addDecorParagraphs(policy.createHeader(STHdrFtr.DEFAULT), decor.header());
        }
        if (!decor.footer().isEmpty()) {
            addDecorParagraphs(policy.createFooter(STHdrFtr.DEFAULT), decor.footer());
        }
    }

    private static void addDecorParagraphs(XWPFHeaderFooter part, List<TextBlock> blocks) {
        for (TextBlock block : blocks) {
            XWPFParagraph paragraph = part.createParagraph();
            paragraph.setSpacingBefore(0);
            paragraph.setSpacingAfter(0);
            for (TextLine line : block.getLines()) {
                TextStyle style = line.style() == null ? TextStyle.DEFAULT : line.style();
                XWPFRun run = paragraph.createRun();
                DocxStyleMapper.applyStyle(run, style);
                run.setText(line.text());
            }
        }
    }
}

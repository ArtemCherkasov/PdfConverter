package converter.export;

import org.apache.poi.util.Units;
import org.apache.poi.xwpf.usermodel.Document;
import org.apache.poi.xwpf.usermodel.LineSpacingRule;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import converter.pdf.PageImage;
import converter.table.BorderSide;
import converter.table.CellBorders;
import converter.table.Edge;
import converter.table.Rectangle;
import converter.table.TableGraph;
import converter.text.TextBlock;
import converter.text.TextLine;
import converter.text.TextStyle;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTDecimalNumber;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTFramePr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTHeight;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRow;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblBorders;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblGrid;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblPPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblWidth;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTc;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcBorders;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTextDirection;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTVMerge;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STHAnchor;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STHeightRule;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STMerge;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STPageOrientation;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTblWidth;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTextDirection;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STVAnchor;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STWrap;

import java.io.ByteArrayInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Строит DOCX по PDF: страницы документа повторяют страницы исходника
 * (количество и ориентация). Таблицы вставляются плавающими ({@code tblpPr}) и
 * привязаны к координатам страницы, текст вне таблиц — абзацами-рамками
 * ({@code framePr}) с теми же координатами, картинки — тоже рамками с размером
 * и позицией из PDF. Поэтому положение объектов не зависит от высот соседних и
 * содержимое не разъезжается на другие страницы. Переносятся начертание, размер,
 * цвет текста, а также видимость, толщина и цвет рамок ячеек.
 */
public final class DocxExporter {

    private static final int TABLE_WIDTH_PERCENT = 5000; // 100% в пятидесятых долях процента
    private static final int TABLE_WIDTH_TWIPS = 9360;
    private static final float DEFAULT_PAGE_WIDTH = 595f;
    private static final float DEFAULT_PAGE_HEIGHT = 842f;
    private static final int POINTS_TO_TWIPS = 20;
    /** Минимальный межстрочный интервал абзаца, иначе Word округляет его до нуля. */
    private static final float MIN_LINE_HEIGHT = 1f;

    public void write(Path target, List<TableGraph> tables) throws IOException {
        write(target, tables, List.of(), defaultLayouts(tables));
    }

    public void write(Path target, List<TableGraph> tables, List<PageLayout> pages) throws IOException {
        write(target, tables, List.of(), pages);
    }

    public void write(Path target, List<TableGraph> tables, List<TextBlock> textBlocks,
                      List<PageLayout> pages) throws IOException {
        try (FileOutputStream out = new FileOutputStream(target.toFile())) {
            write(out, tables, textBlocks, pages);
        }
    }

    public void write(OutputStream out, List<TableGraph> tables) throws IOException {
        write(out, tables, List.of(), defaultLayouts(tables));
    }

    public void write(OutputStream out, List<TableGraph> tables, List<PageLayout> pages) throws IOException {
        write(out, tables, List.of(), pages);
    }

    public void write(OutputStream out, List<TableGraph> tables, List<TextBlock> textBlocks,
                      List<PageLayout> pages) throws IOException {
        write(out, tables, textBlocks, List.of(), pages);
    }

    public void write(Path target, List<TableGraph> tables, List<TextBlock> textBlocks,
                      List<PageImage> images, List<PageLayout> pages) throws IOException {
        try (FileOutputStream out = new FileOutputStream(target.toFile())) {
            write(out, tables, textBlocks, images, pages);
        }
    }

    public void write(OutputStream out, List<TableGraph> tables, List<TextBlock> textBlocks,
                      List<PageImage> images, List<PageLayout> pages) throws IOException {
        try (XWPFDocument document = new XWPFDocument()) {
            int pageCount = Math.max(pages.size(), pageCountOf(tables, textBlocks, images));
            for (int page = 0; page < pageCount; page++) {
                boolean last = page == pageCount - 1;
                addPage(document,
                        pageTables(tables, page), pageBlocks(textBlocks, page), pageImages(images, page),
                        layoutOf(pages, page), last);
            }
            document.write(out);
        }
    }

    /** Одна страница DOCX: картинки, таблицы и абзацы своей страницы, затем разрыв секции. */
    private void addPage(XWPFDocument document, List<TableGraph> tables, List<TextBlock> blocks,
                         List<PageImage> images, PageLayout layout, boolean last) {
        // Картинки добавляем первыми — тогда текст и таблицы лягут поверх них.
        List<PageImage> orderedImages = new ArrayList<>(images);
        orderedImages.sort(Comparator.comparingDouble((PageImage image) -> image.top())
                .thenComparingDouble(PageImage::left));
        for (PageImage image : orderedImages) {
            addImage(document, image);
        }

        List<PageItem> items = new ArrayList<>();
        for (TableGraph table : tables) {
            items.add(new PageItem(bounds(table), table, null));
        }
        for (TextBlock block : blocks) {
            items.add(new PageItem(new float[]{block.getLeft(), block.getTop(),
                    block.getRight(), block.getBottom()}, null, block));
        }
        items.sort(Comparator.comparingDouble((PageItem item) -> item.box()[1])
                .thenComparingDouble(item -> item.box()[0]));

        boolean previousTable = false;

        for (PageItem item : items) {
            if (item.table() != null) {
                if (previousTable) {
                    // Две плавающие таблицы подряд Word может склеить.
                    addThinParagraph(document);
                }
                addTable(document, item.table());
                previousTable = true;
            } else {
                addTextBlock(document, item.block());
                previousTable = false;
            }
        }

        XWPFParagraph end = document.createParagraph();
        end.setSpacingBefore(0);
        end.setSpacingAfter(0);
        end.setSpacingBetween(MIN_LINE_HEIGHT, LineSpacingRule.EXACT);
        if (last) {
            applyPageLayout(bodySection(document), layout);
        } else {
            var paragraphProperties = end.getCTP().isSetPPr()
                    ? end.getCTP().getPPr()
                    : end.getCTP().addNewPPr();
            applyPageLayout(paragraphProperties.addNewSectPr(), layout);
        }
    }

    /** Пустой абзац минимальной высоты: разделитель между соседними таблицами. */
    private static void addThinParagraph(XWPFDocument document) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setSpacingBefore(0);
        paragraph.setSpacingAfter(0);
        paragraph.setSpacingBetween(MIN_LINE_HEIGHT, LineSpacingRule.EXACT);
    }

    /**
     * Абзацы текста вне таблиц: каждая строка — абзац-рамка, привязанный к
     * координатам страницы (поэтому строки не влияют на поток и не плывут).
     */
    private static void addTextBlock(XWPFDocument document, TextBlock block) {
        for (TextLine line : block.getLines()) {
            TextStyle style = line.style() == null ? TextStyle.DEFAULT : line.style();

            XWPFParagraph paragraph = document.createParagraph();
            paragraph.setSpacingBefore(0);
            paragraph.setSpacingAfter(0);
            paragraph.setSpacingBetween(style.fontSize() * 1.15f, LineSpacingRule.EXACT);
            paragraph.setIndentationLeft(0);
            paragraph.setAlignment(ParagraphAlignment.LEFT);

            XWPFRun run = paragraph.createRun();
            applyStyle(run, style);
            run.setText(line.text());

            var paragraphProperties = paragraph.getCTP().isSetPPr()
                    ? paragraph.getCTP().getPPr()
                    : paragraph.getCTP().addNewPPr();
            CTFramePr frame = paragraphProperties.isSetFramePr()
                    ? paragraphProperties.getFramePr()
                    : paragraphProperties.addNewFramePr();
            frame.setWrap(STWrap.NONE);
            frame.setHAnchor(STHAnchor.PAGE);
            frame.setVAnchor(STVAnchor.PAGE);
            frame.setX(BigInteger.valueOf(Math.max(0, Math.round(line.left() * POINTS_TO_TWIPS))));
            frame.setY(BigInteger.valueOf(Math.max(0, Math.round(line.top() * POINTS_TO_TWIPS))));
            frame.setHSpace(BigInteger.ZERO);
            frame.setVSpace(BigInteger.ZERO);
            frame.setAnchorLock(true);
        }
    }

    /**
     * Картинка в абзаце-рамке: положение и размер берутся из PDF.
     */
    private static void addImage(XWPFDocument document, PageImage image) {
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setSpacingBefore(0);
        paragraph.setSpacingAfter(0);
        paragraph.setAlignment(ParagraphAlignment.LEFT);

        XWPFRun run = paragraph.createRun();
        try (ByteArrayInputStream in = new ByteArrayInputStream(image.png())) {
            run.addPicture(in, Document.PICTURE_TYPE_PNG, "image.png",
                    Units.toEMU(image.width()), Units.toEMU(image.height()));
        } catch (Exception exception) {
            // битые картинки не должны ломать конвертацию
            return;
        }

        var paragraphProperties = paragraph.getCTP().isSetPPr()
                ? paragraph.getCTP().getPPr()
                : paragraph.getCTP().addNewPPr();
        CTFramePr frame = paragraphProperties.isSetFramePr()
                ? paragraphProperties.getFramePr()
                : paragraphProperties.addNewFramePr();
        frame.setWrap(STWrap.NONE);
        frame.setHAnchor(STHAnchor.PAGE);
        frame.setVAnchor(STVAnchor.PAGE);
        frame.setX(BigInteger.valueOf(Math.max(0, Math.round(image.left() * POINTS_TO_TWIPS))));
        frame.setY(BigInteger.valueOf(Math.max(0, Math.round(image.top() * POINTS_TO_TWIPS))));
        frame.setHSpace(BigInteger.ZERO);
        frame.setVSpace(BigInteger.ZERO);
        frame.setAnchorLock(true);
    }

    private static void applyStyle(XWPFRun run, TextStyle style) {
        run.setFontFamily(style.fontName());
        run.setFontSize(style.pointSize());
        run.setBold(style.bold());
        run.setItalic(style.italic());
        run.setColor(style.color() == null ? TextStyle.DEFAULT_COLOR : style.color());
    }

    private static CTSectPr bodySection(XWPFDocument document) {
        return document.getDocument().getBody().isSetSectPr()
                ? document.getDocument().getBody().getSectPr()
                : document.getDocument().getBody().addNewSectPr();
    }

    private static void applyPageLayout(CTSectPr section, PageLayout layout) {
        CTPageSz size = section.isSetPgSz() ? section.getPgSz() : section.addNewPgSz();
        size.setW(BigInteger.valueOf(Math.round(layout.widthPoints() * POINTS_TO_TWIPS)));
        size.setH(BigInteger.valueOf(Math.round(layout.heightPoints() * POINTS_TO_TWIPS)));
        size.setOrient(layout.landscape() ? STPageOrientation.LANDSCAPE : STPageOrientation.PORTRAIT);

        // Нулевые поля: координаты PDF совпадают с координатами страницы.
        CTPageMar margins = section.isSetPgMar() ? section.getPgMar() : section.addNewPgMar();
        margins.setLeft(BigInteger.ZERO);
        margins.setRight(BigInteger.ZERO);
        margins.setTop(BigInteger.ZERO);
        margins.setBottom(BigInteger.ZERO);
        margins.setHeader(BigInteger.ZERO);
        margins.setFooter(BigInteger.ZERO);
        margins.setGutter(BigInteger.ZERO);
    }

    private static List<PageLayout> defaultLayouts(List<TableGraph> tables) {
        List<PageLayout> layouts = new ArrayList<>();
        for (int page = 0; page < pageCountOf(tables, List.of()); page++) {
            layouts.add(new PageLayout(DEFAULT_PAGE_WIDTH, DEFAULT_PAGE_HEIGHT));
        }
        return layouts;
    }

    private static PageLayout layoutOf(List<PageLayout> pages, int page) {
        return page < pages.size()
                ? pages.get(page)
                : new PageLayout(DEFAULT_PAGE_WIDTH, DEFAULT_PAGE_HEIGHT);
    }

    private static int pageCountOf(List<TableGraph> tables, List<TextBlock> blocks) {
        return pageCountOf(tables, blocks, List.of());
    }

    private static int pageCountOf(List<TableGraph> tables, List<TextBlock> blocks,
                                   List<PageImage> images) {
        int count = 0;
        for (TableGraph table : tables) {
            count = Math.max(count, table.getPageIndex() + 1);
        }
        for (TextBlock block : blocks) {
            count = Math.max(count, block.getPageIndex() + 1);
        }
        for (PageImage image : images) {
            count = Math.max(count, image.pageIndex() + 1);
        }
        return Math.max(count, tables.isEmpty() && blocks.isEmpty() && images.isEmpty() ? 0 : 1);
    }

    private static List<TableGraph> pageTables(List<TableGraph> tables, int page) {
        List<TableGraph> result = new ArrayList<>();
        for (TableGraph table : tables) {
            if (Math.max(table.getPageIndex(), 0) == page) {
                result.add(table);
            }
        }
        return result;
    }

    private static List<TextBlock> pageBlocks(List<TextBlock> blocks, int page) {
        List<TextBlock> result = new ArrayList<>();
        for (TextBlock block : blocks) {
            if (block.getPageIndex() == page) {
                result.add(block);
            }
        }
        return result;
    }

    private static List<PageImage> pageImages(List<PageImage> images, int page) {
        List<PageImage> result = new ArrayList<>();
        for (PageImage image : images) {
            if (image.pageIndex() == page) {
                result.add(image);
            }
        }
        return result;
    }

    /** Габарит таблицы по её итоговым ячейкам: {left, top, right, bottom}. */
    private static float[] bounds(TableGraph graph) {
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for (Rectangle block : graph.getMergeRectangles()) {
            for (float[] point : block.getPoints()) {
                minX = Math.min(minX, point[0]);
                minY = Math.min(minY, point[1]);
                maxX = Math.max(maxX, point[0]);
                maxY = Math.max(maxY, point[1]);
            }
        }
        if (minX > maxX) {
            return new float[]{0, 0, 0, 0};
        }
        return new float[]{minX, minY, maxX, maxY};
    }

    /** @return фактическая высота таблицы в потоке Word, в пунктах */
    private void addTable(XWPFDocument document, TableGraph graph) {
        List<Rectangle> blocks = graph.getMergeRectangles();
        if (blocks.isEmpty()) {
            return;
        }

        int blockRows = 0;
        int blockCols = 0;
        for (Rectangle block : blocks) {
            blockRows = Math.max(blockRows, block.getRow() + block.getYMerge() + 1);
            blockCols = Math.max(blockCols, block.getCol() + block.getXMerge() + 1);
        }

        List<Float> xs = gridCoords(graph, true);
        List<Float> ys = gridCoords(graph, false);
        // Таблица покрывает всю сетку: колонки/строки, где в исходнике нет полных
        // ячеек, всё равно должны попасть в DOCX — иначе пропадают рамки.
        int rows = Math.max(1, Math.max(blockRows, ys.size() - 1));
        int cols = Math.max(1, Math.max(blockCols, xs.size() - 1));

        XWPFTable table = document.createTable(rows, cols);
        applyTableLayout(table, graph, rows, cols, xs, ys);

        // Пустые абзацы надо проставить до удаления ячеек: после removeTc списки POI устаревают.
        for (XWPFTableRow row : table.getRows()) {
            for (XWPFTableCell cell : row.getTableCells()) {
                if (cell.getCTTc().sizeOfPArray() == 0) {
                    cell.getCTTc().addNewP();
                }
            }
        }

        boolean[][] covered = new boolean[rows][cols];
        boolean[][] inBlock = new boolean[rows][cols];
        for (Rectangle block : blocks) {
            int span = block.getXMerge() + 1;
            int blockHeight = block.getYMerge() + 1;
            for (int r = block.getRow(); r < block.getRow() + blockHeight; r++) {
                for (int c = block.getCol(); c < block.getCol() + span; c++) {
                    inBlock[r][c] = true;
                    if (c != block.getCol()) {
                        covered[r][c] = true;
                    }
                }
            }
            mergeCells(table, block, span, blockHeight);
        }

        // Участки вне шаблона (там, где в PDF нет полных ячеек) оставляем
        // отдельными колонками: иначе Word при разных объединениях в соседних
        // строках дорисовывает линию там, где в PDF её нет.
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (inBlock[r][c]) {
                    continue;
                }
                CellBorders borders = CellBorders.NONE;
                if (xs.size() == cols + 1 && ys.size() == rows + 1) {
                    borders = graph.bordersFor(xs.get(c), ys.get(r),
                            xs.get(c + 1), ys.get(r + 1));
                }
                applyBorders(table.getRow(r).getCell(c), borders);
            }
        }

        // Текст и выравнивание — до удаления ячеек, пока индексы колонок исходные.
        for (Rectangle block : blocks) {
            fillCell(table.getRow(block.getRow()).getCell(block.getCol()), block);
            // Рамки ставим на каждую строку блока: у вертикально объединённых
            // ячеек CONTINUE-строки иначе остаются без боковых границ.
            applyBlockBorders(table, block);
        }

        for (int r = rows - 1; r >= 0; r--) {
            CTRow row = table.getRow(r).getCtRow();
            for (int c = cols - 1; c >= 0; c--) {
                if (covered[r][c]) {
                    row.removeTc(c);
                }
            }
        }
    }

    /** Переносит строки текста, начертание, поворот и выравнивание в ячейку DOCX. */
    private static void fillCell(XWPFTableCell cell, Rectangle block) {
        cell.setVerticalAlignment(switch (block.getVerticalAlignment()) {
            case CENTER -> XWPFTableCell.XWPFVertAlign.CENTER;
            case BOTTOM -> XWPFTableCell.XWPFVertAlign.BOTTOM;
            default -> XWPFTableCell.XWPFVertAlign.TOP;
        });

        TextStyle style = block.getTextStyle() == null ? TextStyle.DEFAULT : block.getTextStyle();
        STTextDirection.Enum direction = switch (block.getTextOrientation()) {
            case 90 -> STTextDirection.BT_LR;
            case 270 -> STTextDirection.TB_RL;
            default -> null;
        };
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
        ParagraphAlignment alignment = switch (block.getTextAlignment()) {
            case CENTER -> ParagraphAlignment.CENTER;
            case RIGHT -> ParagraphAlignment.RIGHT;
            default -> ParagraphAlignment.LEFT;
        };
        for (String line : lines) {
            XWPFParagraph paragraph = cell.addParagraph();
            paragraph.setSpacingBefore(0);
            paragraph.setSpacingAfter(0);
            paragraph.setSpacingBetween(style.fontSize() * 1.1f, LineSpacingRule.EXACT);
            paragraph.setAlignment(alignment);
            XWPFRun run = paragraph.createRun();
            applyStyle(run, style);
            run.setText(line);
        }
    }

    /** Рамки блока: внешние стороны на своих местах, внутренние — невидимые. */
    private static void applyBlockBorders(XWPFTable table, Rectangle block) {
        int height = block.getYMerge() + 1;
        CellBorders borders = block.getBorders();
        for (int i = 0; i < height; i++) {
            XWPFTableCell cell = table.getRow(block.getRow() + i).getCell(block.getCol());
            CellBorders rowBorders = new CellBorders(
                    i == 0 ? borders.top() : BorderSide.NONE,
                    borders.right(),
                    i == height - 1 ? borders.bottom() : BorderSide.NONE,
                    borders.left());
            applyBorders(cell, rowBorders);
        }
    }

    /** Рамки ячейки по стилю из PDF: невидимые стороны остаются невидимыми. */
    private static void applyBorders(XWPFTableCell cell, CellBorders borders) {
        if (borders == null) {
            return;
        }
        CTTc tc = cell.getCTTc();
        CTTcPr properties = tc.isSetTcPr() ? tc.getTcPr() : tc.addNewTcPr();
        CTTcBorders tcBorders = properties.isSetTcBorders()
                ? properties.getTcBorders()
                : properties.addNewTcBorders();
        applyBorderSide(tcBorders.isSetTop() ? tcBorders.getTop() : tcBorders.addNewTop(),
                borders.top());
        applyBorderSide(tcBorders.isSetRight() ? tcBorders.getRight() : tcBorders.addNewRight(),
                borders.right());
        applyBorderSide(tcBorders.isSetBottom() ? tcBorders.getBottom() : tcBorders.addNewBottom(),
                borders.bottom());
        applyBorderSide(tcBorders.isSetLeft() ? tcBorders.getLeft() : tcBorders.addNewLeft(),
                borders.left());
    }

    private static void applyBorderSide(CTBorder border, BorderSide side) {
        if (side == null || !side.visible()) {
            border.setVal(STBorder.NIL);
            return;
        }
        border.setVal(STBorder.SINGLE);
        border.setSz(BigInteger.valueOf(Math.max(2, Math.round(side.width() * 8f))));
        border.setSpace(BigInteger.ZERO);
        border.setColor(side.color() == null ? "000000" : side.color().replace("#", ""));
    }

    /** Проставляет gridSpan / vMerge для одного блока ячеек. */
    private static void mergeCells(XWPFTable table, Rectangle block, int span, int height) {
        if (span == 1 && height == 1) {
            return;
        }
        for (int i = 0; i < height; i++) {
            XWPFTableCell cell = table.getRow(block.getRow() + i).getCell(block.getCol());
            CTTc tc = cell.getCTTc();
            CTTcPr properties = tc.isSetTcPr() ? tc.getTcPr() : tc.addNewTcPr();
            if (span > 1) {
                setGridSpan(cell, span);
            }
            if (height > 1) {
                CTVMerge merge = properties.isSetVMerge() ? properties.getVMerge() : properties.addNewVMerge();
                merge.setVal(i == 0 ? STMerge.RESTART : STMerge.CONTINUE);
            }
        }
    }

    private static void setGridSpan(XWPFTableCell cell, int span) {
        CTTc tc = cell.getCTTc();
        CTTcPr properties = tc.isSetTcPr() ? tc.getTcPr() : tc.addNewTcPr();
        CTDecimalNumber gridSpan = properties.isSetGridSpan()
                ? properties.getGridSpan()
                : properties.addNewGridSpan();
        gridSpan.setVal(BigInteger.valueOf(span));
    }

    /**
     * Размеры таблицы и её абсолютное положение по координатам PDF.
     */
    private static void applyTableLayout(XWPFTable table, TableGraph graph, int rows, int cols,
                                         List<Float> xs, List<Float> ys) {
        CTTblPr properties = table.getCTTbl().getTblPr();

        float[] bounds = bounds(graph);

        int tableWidth = xs.size() >= 2
                ? Math.max(1, Math.round((xs.get(xs.size() - 1) - xs.get(0)) * POINTS_TO_TWIPS))
                : TABLE_WIDTH_TWIPS;

        CTTblWidth width = properties.isSetTblW() ? properties.getTblW() : properties.addNewTblW();
        if (xs.size() >= 2) {
            width.setType(STTblWidth.DXA);
            width.setW(BigInteger.valueOf(tableWidth));
        } else {
            width.setType(STTblWidth.PCT);
            width.setW(BigInteger.valueOf(TABLE_WIDTH_PERCENT));
        }

        // Абсолютное положение: таблица привязана к странице, как в PDF.
        CTTblPPr position = properties.isSetTblpPr()
                ? properties.getTblpPr()
                : properties.addNewTblpPr();
        position.setVertAnchor(STVAnchor.PAGE);
        position.setHorzAnchor(STHAnchor.PAGE);
        position.setTblpX(BigInteger.valueOf(Math.max(0, Math.round(bounds[0] * POINTS_TO_TWIPS))));
        position.setTblpY(BigInteger.valueOf(Math.max(0, Math.round(bounds[1] * POINTS_TO_TWIPS))));

        CTTblGrid grid = table.getCTTbl().getTblGrid();
        if (grid == null) {
            grid = table.getCTTbl().addNewTblGrid();
        }
        while (grid.sizeOfGridColArray() > 0) {
            grid.removeGridCol(0);
        }
        int[] columnWidths = columnWidths(xs, cols, tableWidth);
        for (int columnWidth : columnWidths) {
            grid.addNewGridCol().setW(BigInteger.valueOf(columnWidth));
        }

        applyRowHeights(table, ys, rows);

        if (properties.isSetTblBorders()) {
            properties.unsetTblBorders();
        }
        // На уровне таблицы границ нет: все линии задаются ячейками, поэтому
        // там, где в PDF линий не было, в DOCX они тоже не появятся.
        CTTblBorders borders = properties.addNewTblBorders();
        setNilBorder(borders.addNewTop());
        setNilBorder(borders.addNewLeft());
        setNilBorder(borders.addNewBottom());
        setNilBorder(borders.addNewRight());
        setNilBorder(borders.addNewInsideH());
        setNilBorder(borders.addNewInsideV());
    }

    private static void setNilBorder(CTBorder border) {
        border.setVal(STBorder.NIL);
    }

    private static int[] columnWidths(List<Float> xs, int cols, int tableWidth) {
        int[] widths = new int[cols];
        if (xs.size() == cols + 1) {
            for (int i = 0; i < cols; i++) {
                widths[i] = Math.max(1, Math.round((xs.get(i + 1) - xs.get(i)) * POINTS_TO_TWIPS));
            }
            return widths;
        }
        int even = Math.max(1, tableWidth / cols);
        for (int i = 0; i < cols; i++) {
            widths[i] = even;
        }
        return widths;
    }

    /** Точные высоты строк: таблица не разъезжается и не переносится на новую страницу. */
    private static void applyRowHeights(XWPFTable table, List<Float> ys, int rows) {
        if (ys.size() != rows + 1) {
            return;
        }
        for (int r = 0; r < rows; r++) {
            float points = Math.max(MIN_LINE_HEIGHT, ys.get(r + 1) - ys.get(r));
            CTRow row = table.getRow(r).getCtRow();
            var properties = row.isSetTrPr() ? row.getTrPr() : row.addNewTrPr();
            CTHeight trHeight = properties.sizeOfTrHeightArray() > 0
                    ? properties.getTrHeightArray(0)
                    : properties.addNewTrHeight();
            trHeight.setHRule(STHeightRule.EXACT);
            trHeight.setVal(BigInteger.valueOf(Math.round(points * POINTS_TO_TWIPS)));
        }
    }

    /** Координаты сетки таблицы по её полным рёбрам (fallback — по ячейкам). */
    private static List<Float> gridCoords(TableGraph graph, boolean xAxis) {
        List<Float> values = new ArrayList<>();
        for (Edge edge : graph.getFullEdges()) {
            values.add(xAxis ? edge.getX1() : edge.getY1());
            values.add(xAxis ? edge.getX2() : edge.getY2());
        }
        if (values.isEmpty()) {
            for (Rectangle block : graph.getMergeRectangles()) {
                for (float[] point : block.getPoints()) {
                    values.add(xAxis ? point[0] : point[1]);
                }
            }
        }
        values.sort(Float::compare);
        List<Float> unique = new ArrayList<>();
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (float value : values) {
            // то же квантование, что и в GridLines, — индексы колонок должны совпадать
            if (seen.add((long) Math.round(value * 10.0f))) {
                unique.add(value);
            }
        }        return unique;
    }

    /** Элемент страницы: таблица или блок текста с габаритом. */
    private record PageItem(float[] box, TableGraph table, TextBlock block) {
    }
}

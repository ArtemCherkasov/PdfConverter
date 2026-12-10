package converter.adapters.docx;

import converter.domain.geometry.Box;
import converter.domain.table.BorderSide;
import converter.domain.table.CellBorders;
import converter.domain.table.Edge;
import converter.domain.table.TableCell;
import converter.domain.table.TableGraph;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTDecimalNumber;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTHeight;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRow;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblBorders;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblGrid;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblPPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblWidth;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTc;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTVMerge;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STHAnchor;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STHeightRule;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STMerge;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTblWidth;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STVAnchor;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Плавающая таблица DOCX по графу ячеек исходного PDF. */
final class DocxTableRenderer {

    private DocxTableRenderer() {
    }

    /** Добавляет плавающую таблицу на текущую страницу документа. */
    static void addTable(XWPFDocument document, TableGraph graph) {
        List<TableCell> blocks = graph.getMergeRectangles();
        if (blocks.isEmpty()) {
            return;
        }

        int blockRows = 0;
        int blockCols = 0;
        for (TableCell block : blocks) {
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
        for (TableCell block : blocks) {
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
                DocxStyleMapper.applyBorders(table.getRow(r).getCell(c), borders);
            }
        }

        // Текст и выравнивание — до удаления ячеек, пока индексы колонок исходные.
        for (TableCell block : blocks) {
            DocxTextRenderer.fillCell(table.getRow(block.getRow()).getCell(block.getCol()), block);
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

    /** Рамки блока: внешние стороны на своих местах, внутренние — невидимые. */
    private static void applyBlockBorders(XWPFTable table, TableCell block) {
        int height = block.getYMerge() + 1;
        CellBorders borders = block.getBorders();
        for (int i = 0; i < height; i++) {
            XWPFTableCell cell = table.getRow(block.getRow() + i).getCell(block.getCol());
            CellBorders rowBorders = new CellBorders(
                    i == 0 ? borders.top() : BorderSide.NONE,
                    borders.right(),
                    i == height - 1 ? borders.bottom() : BorderSide.NONE,
                    borders.left());
            DocxStyleMapper.applyBorders(cell, rowBorders);
        }
    }

    /** Проставляет gridSpan / vMerge для одного блока ячеек. */
    private static void mergeCells(XWPFTable table, TableCell block, int span, int height) {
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

    /** Размеры таблицы и её абсолютное положение по координатам PDF. */
    private static void applyTableLayout(XWPFTable table, TableGraph graph, int rows, int cols,
                                         List<Float> xs, List<Float> ys) {
        CTTblPr properties = table.getCTTbl().getTblPr();

        Box bounds = graph.bounds();

        int tableWidth = xs.size() >= 2
                ? Math.max(1, DocxUnits.toTwips(xs.get(xs.size() - 1) - xs.get(0)))
                : DocxUnits.TABLE_WIDTH_TWIPS;

        CTTblWidth width = properties.isSetTblW() ? properties.getTblW() : properties.addNewTblW();
        if (xs.size() >= 2) {
            width.setType(STTblWidth.DXA);
            width.setW(BigInteger.valueOf(tableWidth));
        } else {
            width.setType(STTblWidth.PCT);
            width.setW(BigInteger.valueOf(DocxUnits.TABLE_WIDTH_PERCENT));
        }

        // Абсолютное положение: таблица привязана к странице, как в PDF.
        CTTblPPr position = properties.isSetTblpPr()
                ? properties.getTblpPr()
                : properties.addNewTblpPr();
        position.setVertAnchor(STVAnchor.PAGE);
        position.setHorzAnchor(STHAnchor.PAGE);
        position.setTblpX(BigInteger.valueOf(Math.max(0, DocxUnits.toTwips(bounds.left()))));
        position.setTblpY(BigInteger.valueOf(Math.max(0, DocxUnits.toTwips(bounds.top()))));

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
        DocxStyleMapper.setNilBorder(borders.addNewTop());
        DocxStyleMapper.setNilBorder(borders.addNewLeft());
        DocxStyleMapper.setNilBorder(borders.addNewBottom());
        DocxStyleMapper.setNilBorder(borders.addNewRight());
        DocxStyleMapper.setNilBorder(borders.addNewInsideH());
        DocxStyleMapper.setNilBorder(borders.addNewInsideV());
    }

    private static int[] columnWidths(List<Float> xs, int cols, int tableWidth) {
        int[] widths = new int[cols];
        if (xs.size() == cols + 1) {
            for (int i = 0; i < cols; i++) {
                widths[i] = Math.max(1, DocxUnits.toTwips(xs.get(i + 1) - xs.get(i)));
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
            float points = Math.max(DocxUnits.MIN_LINE_HEIGHT, ys.get(r + 1) - ys.get(r));
            CTRow row = table.getRow(r).getCtRow();
            var properties = row.isSetTrPr() ? row.getTrPr() : row.addNewTrPr();
            CTHeight trHeight = properties.sizeOfTrHeightArray() > 0
                    ? properties.getTrHeightArray(0)
                    : properties.addNewTrHeight();
            trHeight.setHRule(STHeightRule.EXACT);
            trHeight.setVal(BigInteger.valueOf(DocxUnits.toTwips(points)));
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
            for (TableCell block : graph.getMergeRectangles()) {
                for (float[] point : block.getPoints()) {
                    values.add(xAxis ? point[0] : point[1]);
                }
            }
        }
        values.sort(Float::compare);
        List<Float> unique = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (float value : values) {
            // то же квантование, что и в GridLines, — индексы колонок должны совпадать
            if (seen.add((long) Math.round(value * 10.0f))) {
                unique.add(value);
            }
        }
        return unique;
    }
}

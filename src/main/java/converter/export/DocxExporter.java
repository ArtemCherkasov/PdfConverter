package converter.export;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import converter.table.Rectangle;
import converter.table.TableGraph;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTDecimalNumber;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRow;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblBorders;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblGrid;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTblWidth;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTc;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTcPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTVMerge;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STMerge;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTblWidth;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.file.Path;
import java.util.List;

/**
 * Строит DOCX с пустыми таблицами по шаблону ячеек каждой таблицы
 * ({@link TableGraph#getMergeRectangles()}): размеры сетки берутся из блоков,
 * объединённые ячейки получают gridSpan/vMerge.
 */
public final class DocxExporter {

    private static final int TABLE_WIDTH_PERCENT = 5000; // 100% в пятидесятых долях процента
    private static final int DEFAULT_TABLE_WIDTH_TWIPS = 9360;
    private static final int BORDER_SIZE = 4;
    private static final String BORDER_COLOR = "000000";

    public void write(Path target, List<TableGraph> tables) throws IOException {
        try (FileOutputStream out = new FileOutputStream(target.toFile())) {
            write(out, tables);
        }
    }

    public void write(OutputStream out, List<TableGraph> tables) throws IOException {
        try (XWPFDocument document = new XWPFDocument()) {
            for (TableGraph table : tables) {
                addTable(document, table);
                // Пустой абзац между таблицами, иначе Word склеит их в одну.
                document.createParagraph();
            }
            document.write(out);
        }
    }

    private void addTable(XWPFDocument document, TableGraph graph) {
        List<Rectangle> blocks = graph.getMergeRectangles();
        if (blocks.isEmpty()) {
            return;
        }

        int rows = 0;
        int cols = 0;
        for (Rectangle block : blocks) {
            rows = Math.max(rows, block.getRow() + block.getYMerge() + 1);
            cols = Math.max(cols, block.getCol() + block.getXMerge() + 1);
        }

        XWPFTable table = document.createTable(rows, cols);
        applyTableLayout(table, cols);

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
            int height = block.getYMerge() + 1;
            for (int r = block.getRow(); r < block.getRow() + height; r++) {
                for (int c = block.getCol(); c < block.getCol() + span; c++) {
                    inBlock[r][c] = true;
                    if (c != block.getCol()) {
                        covered[r][c] = true;
                    }
                }
            }
            mergeCells(table, block, span, height);
        }

        // Колонки, не покрытые шаблоном (в исходнике там линий нет), собираем
        // в одну пустую ячейку, чтобы не плодить лишние ячейки в строке.
        for (int r = 0; r < rows; r++) {
            int c = 0;
            while (c < cols) {
                if (inBlock[r][c]) {
                    c++;
                    continue;
                }
                int start = c;
                while (c < cols && !inBlock[r][c]) {
                    c++;
                }
                int span = c - start;
                if (span > 1) {
                    setGridSpan(table.getRow(r).getCell(start), span);
                    for (int k = start + 1; k < c; k++) {
                        covered[r][k] = true;
                    }
                }
            }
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

    /** Ширина 100%, сетка колонок и одинарные границы со всех сторон. */
    private static void applyTableLayout(XWPFTable table, int cols) {
        CTTblPr properties = table.getCTTbl().getTblPr();

        CTTblWidth width = properties.isSetTblW() ? properties.getTblW() : properties.addNewTblW();
        width.setType(STTblWidth.PCT);
        width.setW(BigInteger.valueOf(TABLE_WIDTH_PERCENT));

        CTTblGrid grid = table.getCTTbl().getTblGrid();
        if (grid == null) {
            grid = table.getCTTbl().addNewTblGrid();
        }
        while (grid.sizeOfGridColArray() > 0) {
            grid.removeGridCol(0);
        }
        int columnWidth = Math.max(1, DEFAULT_TABLE_WIDTH_TWIPS / cols);
        for (int i = 0; i < cols; i++) {
            grid.addNewGridCol().setW(BigInteger.valueOf(columnWidth));
        }

        if (properties.isSetTblBorders()) {
            properties.unsetTblBorders();
        }
        CTTblBorders borders = properties.addNewTblBorders();
        setBorder(borders.addNewTop());
        setBorder(borders.addNewLeft());
        setBorder(borders.addNewBottom());
        setBorder(borders.addNewRight());
        setBorder(borders.addNewInsideH());
        setBorder(borders.addNewInsideV());
    }

    private static void setBorder(CTBorder border) {
        border.setVal(STBorder.SINGLE);
        border.setSz(BigInteger.valueOf(BORDER_SIZE));
        border.setSpace(BigInteger.ZERO);
        border.setColor(BORDER_COLOR);
    }
}

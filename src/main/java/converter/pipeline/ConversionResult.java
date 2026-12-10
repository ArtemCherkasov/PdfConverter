package converter.pipeline;

import converter.pdf.PageImage;
import converter.table.TableGraph;
import converter.text.TextBlock;

import java.nio.file.Path;
import java.util.List;

/**
 * Результат конвертации: входной PDF, созданный DOCX, список SVG, найденные
 * таблицы, блоки текста вне таблиц и изображения.
 */
public record ConversionResult(Path pdf, Path docx, List<Path> svgFiles,
                               List<TableGraph> tables, List<TextBlock> textBlocks,
                               List<PageImage> images) {

    public int tableCount() {
        return tables.size();
    }
}

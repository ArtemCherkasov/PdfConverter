package converter.pipeline;

import converter.table.TableGraph;

import java.nio.file.Path;
import java.util.List;

/**
 * Результат конвертации: входной PDF, созданный DOCX, список SVG и найденные таблицы.
 */
public record ConversionResult(Path pdf, Path docx, List<Path> svgFiles, List<TableGraph> tables) {

    public int tableCount() {
        return tables.size();
    }
}

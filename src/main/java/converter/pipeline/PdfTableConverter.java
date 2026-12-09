package converter.pipeline;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import converter.export.DocxExporter;
// import export.converter.SvgExporter; // выгрузка SVG временно отключена
import converter.table.CoordinateAligner;
import converter.table.TableCounter;
import converter.table.TableGraph;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Конвейер конвертации: поиск таблиц в PDF → выравнивание координат →
 * постобработка графов → выгрузка DOCX (выгрузка SVG временно отключена).
 */
public final class PdfTableConverter {

    private final TableCounter tableCounter = new TableCounter();
    private final DocxExporter docxExporter = new DocxExporter();
    // private final SvgExporter svgExporter = new SvgExporter(); // SVG пока не нужны

    public ConversionResult convert(Path pdfPath, Path outputDir) throws IOException {
        List<TableGraph> tables = readTables(pdfPath);
        CoordinateAligner.align(tables);
        tables.forEach(TableGraph::prepare);

        Path docxPath = outputDir.resolve(changeExtension(pdfPath.getFileName().toString(), ".docx"));
        docxExporter.write(docxPath, tables);

        // Выгрузка SVG пока не нужна — включить при необходимости.
        // List<Path> svgFiles = svgExporter.writeAll(tables, outputDir);
        List<Path> svgFiles = List.of();

        return new ConversionResult(pdfPath, docxPath, List.copyOf(svgFiles), List.copyOf(tables));
    }

    private List<TableGraph> readTables(Path pdfPath) throws IOException {
        try (PDDocument pdf = Loader.loadPDF(pdfPath.toFile())) {
            return tableCounter.findTables(pdf);
        }
    }

    private static String changeExtension(String fileName, String extension) {
        int dot = fileName.lastIndexOf('.');
        return (dot < 0 ? fileName : fileName.substring(0, dot)) + extension;
    }
}

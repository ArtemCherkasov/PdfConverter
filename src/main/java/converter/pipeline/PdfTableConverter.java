package converter.pipeline;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import converter.export.DocxExporter;
// import export.converter.SvgExporter; // выгрузка SVG временно отключена
import converter.export.PageLayout;
import converter.export.TableGraphXmlExporter;
import converter.pdf.PageImage;
import converter.pdf.PageImageExtractor;
import converter.pdf.PageTextExtractor;
import converter.pdf.TextChunk;
import converter.table.CoordinateAligner;
import converter.table.RectangleTextBinder;
import converter.table.TableCounter;
import converter.table.TableGraph;
import converter.text.TextBlock;
import converter.text.TextBlockExtractor;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Конвейер конвертации: поиск таблиц в PDF → выравнивание координат →
 * постобработка графов → заполнение ячеек текстом → текст вне таблиц →
 * выгрузка DOCX и XML (выгрузка SVG временно отключена).
 */
public final class PdfTableConverter {

    private final TableCounter tableCounter = new TableCounter();
    private final DocxExporter docxExporter = new DocxExporter();
    private final TableGraphXmlExporter xmlExporter = new TableGraphXmlExporter();
    // private final SvgExporter svgExporter = new SvgExporter(); // SVG пока не нужны

    public ConversionResult convert(Path pdfPath, Path outputDir) throws IOException {
        List<TableGraph> tables;
        List<TextBlock> textBlocks;
        List<PageImage> images;
        List<PageLayout> pages;
        try (PDDocument pdf = Loader.loadPDF(pdfPath.toFile())) {
            tables = tableCounter.findTables(pdf);
            CoordinateAligner.align(tables);
            tables.forEach(TableGraph::prepare);
            bindText(tables, pdf);
            textBlocks = readTextBlocks(pdf, tables);
            images = readImages(pdf);
            pages = pageLayouts(pdf);
        }

        Path docxPath = outputDir.resolve(changeExtension(pdfPath.getFileName().toString(), ".docx"));
        docxExporter.write(docxPath, tables, textBlocks, images, pages);
        xmlExporter.writeAll(tables, outputDir);

        // Выгрузка SVG пока не нужна — включить при необходимости.
        // List<Path> svgFiles = svgExporter.writeAll(tables, outputDir);
        List<Path> svgFiles = List.of();

        return new ConversionResult(pdfPath, docxPath, List.copyOf(svgFiles),
                List.copyOf(tables), List.copyOf(textBlocks), List.copyOf(images));
    }

    /** Извлекает изображения всех страниц документа. */
    private static List<PageImage> readImages(PDDocument pdf) throws IOException {
        PageImageExtractor extractor = new PageImageExtractor();
        List<PageImage> images = new ArrayList<>();
        for (int page = 0; page < pdf.getNumberOfPages(); page++) {
            images.addAll(extractor.extract(pdf.getPage(page), page));
        }
        return images;
    }

    /** Проставляет в ячейки таблиц текст, найденный в их координатах. */
    private static void bindText(List<TableGraph> tables, PDDocument pdf) throws IOException {
        PageTextExtractor extractor = new PageTextExtractor(pdf);
        for (TableGraph table : tables) {
            List<TextChunk> chunks = extractor.extract(table.getPageIndex());
            RectangleTextBinder.bind(table, chunks);
        }
    }

    /** Собирает текст вне таблиц по всем страницам документа. */
    private static List<TextBlock> readTextBlocks(PDDocument pdf, List<TableGraph> tables)
            throws IOException {
        PageTextExtractor extractor = new PageTextExtractor(pdf);
        List<TextBlock> blocks = new ArrayList<>();
        for (int page = 0; page < pdf.getNumberOfPages(); page++) {
            List<TextChunk> chunks = extractor.extract(page);
            blocks.addAll(TextBlockExtractor.extract(page, chunks, tablesOnPage(tables, page)));
        }
        return blocks;
    }

    private static List<TableGraph> tablesOnPage(List<TableGraph> tables, int page) {
        List<TableGraph> result = new ArrayList<>();
        for (TableGraph table : tables) {
            if (table.getPageIndex() == page) {
                result.add(table);
            }
        }
        return result;
    }

    /** Размеры и ориентация страниц исходного PDF. */
    private static List<PageLayout> pageLayouts(PDDocument pdf) {
        List<PageLayout> layouts = new ArrayList<>();
        for (int index = 0; index < pdf.getNumberOfPages(); index++) {
            PDPage page = pdf.getPage(index);
            PDRectangle box = page.getMediaBox();
            float width = box.getWidth();
            float height = box.getHeight();
            int rotation = page.getRotation();
            if (rotation == 90 || rotation == 270) {
                float swap = width;
                width = height;
                height = swap;
            }
            layouts.add(new PageLayout(width, height));
        }
        return layouts;
    }

    private static String changeExtension(String fileName, String extension) {
        int dot = fileName.lastIndexOf('.');
        return (dot < 0 ? fileName : fileName.substring(0, dot)) + extension;
    }
}

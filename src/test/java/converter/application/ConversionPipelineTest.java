package converter.application;

import converter.domain.geometry.PageGeometry;
import converter.domain.geometry.PageLines;
import converter.domain.image.PageImage;
import converter.domain.page.DocumentContent;
import converter.domain.table.TableGraph;
import converter.domain.text.TextBlock;
import converter.domain.text.TextFragment;
import converter.port.export.DocumentExporter;
import converter.port.input.PageContentExtractor;
import converter.port.input.PdfDocumentReader;
import converter.port.input.PdfDocumentReaderFactory;
import converter.port.table.TableDetector;
import converter.port.table.TextBinder;
import converter.port.text.TextBlockBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConversionPipelineTest {

    @TempDir
    Path workDir;

    @Test
    void runsConfiguredExportersInOrderAndAggregatesResult() throws IOException {
        TableGraph table = new TableGraph();
        table.setPageIndex(0);
        TextFragment fragment = new TextFragment("x", 0, 0, 0, 10, 10);
        FakePage page = new FakePage(PageGeometry.A4,
                new PageLines(List.of(), List.of()), List.of(fragment), List.of());
        RecordingDetector detector = new RecordingDetector(Map.of(0, List.of(table)));
        RecordingBinder binder = new RecordingBinder();
        RecordingBlockBuilder blockBuilder = new RecordingBlockBuilder();

        List<String> callOrder = new ArrayList<>();
        RecordingExporter docx = new RecordingExporter("docx", callOrder, workDir);
        RecordingExporter xml = new RecordingExporter("xml", callOrder, workDir);
        RecordingExporter svg = new RecordingExporter("svg", callOrder, workDir);

        ConversionPipeline pipeline = new ConversionPipeline(
                new FakeFactory(new FakeReader(List.of(page))), detector, binder, blockBuilder);
        ConversionResult result = pipeline.convert(new ConversionConfig(
                Path.of("input.pdf"), workDir, List.of(docx, xml, svg)));

        assertEquals(List.of("docx", "xml", "svg"), callOrder);
        assertEquals(docx.file(), result.docx());
        assertEquals(svg.file(), result.svgFiles().get(0));
        assertEquals(1, result.tableCount());
        assertEquals(List.of(fragment), binder.fragments.get(table));
        assertEquals(List.of(table), blockBuilder.tables.get(0));
        assertEquals(3, result.outputs().size());
    }

    @Test
    void skipsFailedPageAndContinues() throws IOException {
        FakePage first = new FakePage(PageGeometry.A4,
                new PageLines(List.of(), List.of()), List.of(), List.of());
        FakePage broken = FakePage.failingLines();
        FakePage third = new FakePage(PageGeometry.A4,
                new PageLines(List.of(), List.of()), List.of(), List.of());
        RecordingDetector detector = new RecordingDetector(Map.of());
        RecordingExporter docx = new RecordingExporter("docx", new ArrayList<>(), workDir);

        ConversionPipeline pipeline = new ConversionPipeline(
                new FakeFactory(new FakeReader(List.of(first, broken, third))),
                detector, new RecordingBinder(), new RecordingBlockBuilder());
        ConversionResult result = pipeline.convert(new ConversionConfig(
                Path.of("input.pdf"), workDir, List.of(docx)));

        assertEquals(List.of(0, 2), detector.calledPages);
        assertEquals(0, result.tableCount());
        assertTrue(result.textBlocks().isEmpty());
    }

    private static final class FakeFactory implements PdfDocumentReaderFactory {

        private final PdfDocumentReader reader;

        FakeFactory(PdfDocumentReader reader) {
            this.reader = reader;
        }

        @Override
        public PdfDocumentReader open(Path pdf) {
            return reader;
        }
    }

    private static final class FakeReader implements PdfDocumentReader {

        private final List<PageContentExtractor> pages;

        FakeReader(List<PageContentExtractor> pages) {
            this.pages = pages;
        }

        @Override
        public int pageCount() {
            return pages.size();
        }

        @Override
        public PageContentExtractor page(int index) {
            return pages.get(index);
        }

        @Override
        public void close() {
        }
    }

    private static final class FakePage implements PageContentExtractor {

        private final PageGeometry geometry;
        private final PageLines lines;
        private final List<TextFragment> text;
        private final List<PageImage> images;
        private final boolean failLines;

        FakePage(PageGeometry geometry, PageLines lines, List<TextFragment> text,
                 List<PageImage> images) {
            this(geometry, lines, text, images, false);
        }

        private FakePage(PageGeometry geometry, PageLines lines, List<TextFragment> text,
                         List<PageImage> images, boolean failLines) {
            this.geometry = geometry;
            this.lines = lines;
            this.text = text;
            this.images = images;
            this.failLines = failLines;
        }

        static FakePage failingLines() {
            return new FakePage(PageGeometry.A4, new PageLines(List.of(), List.of()),
                    List.of(), List.of(), true);
        }

        @Override
        public PageGeometry geometry() {
            return geometry;
        }

        @Override
        public PageLines lines() throws IOException {
            if (failLines) {
                throw new IOException("broken page");
            }
            return lines;
        }

        @Override
        public List<TextFragment> text() {
            return text;
        }

        @Override
        public List<PageImage> images() {
            return images;
        }
    }

    private static final class RecordingDetector implements TableDetector {

        private final Map<Integer, List<TableGraph>> byPage;
        private final List<Integer> calledPages = new ArrayList<>();

        RecordingDetector(Map<Integer, List<TableGraph>> byPage) {
            this.byPage = byPage;
        }

        @Override
        public List<TableGraph> detect(int pageIndex, PageLines lines) {
            calledPages.add(pageIndex);
            return byPage.getOrDefault(pageIndex, List.of());
        }
    }

    private static final class RecordingBinder implements TextBinder {

        private final Map<TableGraph, List<TextFragment>> fragments = new LinkedHashMap<>();

        @Override
        public void bind(TableGraph table, List<TextFragment> text) {
            fragments.put(table, text);
        }
    }

    private static final class RecordingBlockBuilder implements TextBlockBuilder {

        private final Map<Integer, List<TableGraph>> tables = new LinkedHashMap<>();

        @Override
        public List<TextBlock> build(int pageIndex, List<TextFragment> fragments,
                                     List<TableGraph> tablesOnPage) {
            tables.put(pageIndex, tablesOnPage);
            return List.of();
        }
    }

    private static final class RecordingExporter implements DocumentExporter {

        private final String id;
        private final List<String> callOrder;
        private final Path outputDir;
        private Path file;

        RecordingExporter(String id, List<String> callOrder, Path outputDir) {
            this.id = id;
            this.callOrder = callOrder;
            this.outputDir = outputDir;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public List<Path> export(DocumentContent document, Path outputDir) {
            callOrder.add(id);
            file = this.outputDir.resolve(id + ".out");
            return List.of(file);
        }

        Path file() {
            return file;
        }
    }
}

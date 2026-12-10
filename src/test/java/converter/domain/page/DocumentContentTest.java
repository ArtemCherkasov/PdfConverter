package converter.domain.page;

import converter.domain.geometry.PageGeometry;
import converter.domain.image.PageImage;
import converter.domain.table.TableGraph;
import converter.domain.text.TextBlock;
import converter.domain.text.TextLine;
import converter.domain.text.TextStyle;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentContentTest {

    private static final Path SOURCE = Path.of("input.pdf");

    @Test
    void emptyInputHasNoPages() {
        DocumentContent document = DocumentContent.fromFlat(
                SOURCE, List.of(), List.of(), List.of(), List.of());

        assertTrue(document.pages().isEmpty());
    }

    @Test
    void tableWithoutPageGoesToFirstPage() {
        TableGraph table = new TableGraph();

        DocumentContent document = DocumentContent.fromFlat(
                SOURCE, List.of(), List.of(table), List.of(), List.of());

        assertEquals(1, document.pages().size());
        assertEquals(List.of(table), document.pages().get(0).tables());
        assertEquals(PageGeometry.A4, document.pages().get(0).geometry());
    }

    @Test
    void missingLayoutsUseA4() {
        TableGraph table = new TableGraph();
        table.setPageIndex(2);

        DocumentContent document = DocumentContent.fromFlat(
                SOURCE, List.of(), List.of(table), List.of(), List.of());

        assertEquals(3, document.pages().size());
        document.pages().forEach(page -> assertEquals(PageGeometry.A4, page.geometry()));
    }

    @Test
    void keepsProvidedLayoutsAndFallsBackToA4() {
        TableGraph table = new TableGraph();
        table.setPageIndex(2);
        PageGeometry custom = new PageGeometry(100f, 200f);

        DocumentContent document = DocumentContent.fromFlat(
                SOURCE, List.of(custom), List.of(table), List.of(), List.of());

        assertEquals(3, document.pages().size());
        assertEquals(custom, document.pages().get(0).geometry());
        assertEquals(PageGeometry.A4, document.pages().get(1).geometry());
        assertEquals(PageGeometry.A4, document.pages().get(2).geometry());
    }

    @Test
    void groupsBlocksAndImagesByExactPage() {
        TextBlock block = block(1);
        PageImage image = new PageImage(1, new byte[]{1}, 0, 0, 5, 5);

        DocumentContent document = DocumentContent.fromFlat(
                SOURCE, List.of(), List.of(), List.of(block), List.of(image));

        assertEquals(2, document.pages().size());
        assertTrue(document.pages().get(0).textBlocks().isEmpty());
        assertTrue(document.pages().get(0).images().isEmpty());
        assertEquals(List.of(block), document.pages().get(1).textBlocks());
        assertEquals(List.of(image), document.pages().get(1).images());
    }

    @Test
    void preservesFlatOrderForExporters() {
        TableGraph later = new TableGraph();
        later.setPageIndex(1);
        TableGraph earlier = new TableGraph();
        earlier.setPageIndex(0);

        DocumentContent document = DocumentContent.fromFlat(
                SOURCE, List.of(), List.of(later, earlier), List.of(), List.of());

        assertEquals(List.of(later, earlier), document.tables());
        assertEquals(List.of(earlier), document.pages().get(0).tables());
        assertEquals(List.of(later), document.pages().get(1).tables());
    }

    private static TextBlock block(int page) {
        TextStyle style = TextStyle.DEFAULT;
        return new TextBlock(page, 0, 0, 10, 10, 0,
                List.of(new TextLine("x", style, 0, 0, 0, 10, 10)), style);
    }
}

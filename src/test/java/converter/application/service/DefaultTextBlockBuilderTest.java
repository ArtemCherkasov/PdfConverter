package converter.application.service;

import converter.domain.table.TableGraph;
import converter.domain.text.TextBlock;
import converter.domain.text.TextFragment;
import converter.domain.text.TextStyle;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultTextBlockBuilderTest {

    private static final TextStyle STYLE = new TextStyle("Arial", 10f, false, false);

    private final DefaultTextBlockBuilder builder = new DefaultTextBlockBuilder();

    @Test
    void skipsTextInsideTables() {
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("inside", 5, 5, 15, 8, 0),
                chunk("outside", 100, 5, 140, 8, 0)), List.of(table()));

        assertEquals(1, blocks.size());
        assertEquals(List.of("outside"), blocks.get(0).getText());
    }

    @Test
    void groupsLinesOfOneParagraphIntoBlock() {
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("Hello", 10, 10, 40, 18, 0),
                chunk("world", 10, 22, 40, 30, 0)), List.of());

        assertEquals(1, blocks.size());
        assertEquals(List.of("Hello", "world"), blocks.get(0).getText());
        assertEquals(STYLE, blocks.get(0).getStyle());
        assertEquals(0, blocks.get(0).getTextOrientation());
    }

    @Test
    void keepsRotatedTextAsRotatedBlock() {
        List<TextBlock> blocks = builder.build(0, List.of(
                new TextFragment("vertical", 90, 30, 10, 38, 50, STYLE)), List.of());

        assertEquals(1, blocks.size());
        assertEquals(90, blocks.get(0).getTextOrientation());
        assertTrue(blocks.get(0).getText().contains("vertical"));
    }

    @Test
    void separatesBlocksWithDifferentStyle() {
        TextStyle bold = new TextStyle("Arial", 12f, true, false);
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("Plain", 10, 10, 40, 18, 0),
                chunk("Bold", 10, 22, 40, 30, 0, bold)), List.of());

        assertEquals(2, blocks.size());
        assertEquals(List.of("Plain"), blocks.get(0).getText());
        assertEquals(List.of("Bold"), blocks.get(1).getText());
        assertTrue(blocks.get(1).getStyle().bold());
    }

    private static TextFragment chunk(String text, float left, float top, float right, float bottom,
                                      int orientation) {
        return new TextFragment(text, orientation, left, top, right, bottom, STYLE);
    }

    private static TextFragment chunk(String text, float left, float top, float right, float bottom,
                                      int orientation, TextStyle style) {
        return new TextFragment(text, orientation, left, top, right, bottom, style);
    }

    /** Таблица 2×2 в координатах 0..20. */
    static TableGraph table() {
        TableGraph graph = new TableGraph();
        graph.addEdge(0, 0, 20, 0);
        graph.addEdge(0, 10, 20, 10);
        graph.addEdge(0, 20, 20, 20);
        graph.addEdge(0, 0, 0, 20);
        graph.addEdge(10, 0, 10, 20);
        graph.addEdge(20, 0, 20, 20);
        graph.prepare();
        return graph;
    }
}

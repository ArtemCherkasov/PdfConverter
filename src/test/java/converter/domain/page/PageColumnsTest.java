package converter.domain.page;

import converter.domain.table.TableGraph;
import converter.domain.text.TextBlock;
import converter.domain.text.TextLine;
import converter.domain.text.TextStyle;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PageColumnsTest {

    private static final TextStyle STYLE = TextStyle.DEFAULT;

    @Test
    void detectsColumnsByEmptyGutters() {
        List<TextBlock> blocks = List.of(
                block(20, 120),
                block(160, 260),
                block(300, 400),
                block(440, 540));

        PageColumns columns = PageColumns.of(blocks, 595f);

        assertTrue(columns.multi());
        assertEquals(4, columns.columns().size());
        assertEquals(20f, columns.columns().get(0).left(), 0.5f);
        assertEquals(540f, columns.columns().get(3).right(), 0.5f);
    }

    @Test
    void tableAcrossGutterPreventsColumns() {
        TableGraph table = new TableGraph();
        table.addEdge(20, 0, 560, 0);
        table.addEdge(20, 10, 560, 10);
        table.addEdge(20, 0, 20, 10);
        table.addEdge(560, 0, 560, 10);
        table.prepare();

        PageColumns columns = PageColumns.of(List.of(
                block(20, 120),
                block(300, 400)), List.of(table), 595f);

        assertFalse(columns.multi());
        assertTrue(columns.columns().isEmpty());
    }

    @Test
    void keepsSingleColumnWhenBlocksOverlap() {
        List<TextBlock> blocks = List.of(
                block(20, 560),
                block(40, 300));

        PageColumns columns = PageColumns.of(blocks, 595f);

        assertFalse(columns.multi());
        assertTrue(columns.columns().isEmpty());
    }

    @Test
    void findsColumnForPoint() {
        PageColumns columns = PageColumns.of(List.of(
                block(20, 120),
                block(300, 400)), 595f);

        assertEquals(20f, columns.at(50f).left(), 0.5f);
        assertEquals(300f, columns.at(350f).left(), 0.5f);
    }

    private static TextBlock block(float left, float right) {
        return new TextBlock(0, left, 10, right, 20, 0,
                List.of(new TextLine("x", STYLE, 0, left, 10, right, 20)), STYLE);
    }
}

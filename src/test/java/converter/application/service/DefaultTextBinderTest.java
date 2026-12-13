package converter.application.service;

import converter.domain.table.TableCell;
import converter.domain.table.TableGraph;
import converter.domain.text.TextFragment;
import converter.testsupport.TableFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultTextBinderTest {

    private final DefaultTextBinder binder = new DefaultTextBinder();

    @Test
    void bindsChunkToCellContainingItsCenter() {
        TableGraph graph = TableFixtures.twoByTwo();
        graph.prepare();

        binder.bind(graph, List.of(
                chunk("A", 2, 2, 8, 8),
                chunk("B", 12, 2, 18, 8),
                chunk("C", 2, 12, 8, 18),
                chunk("D", 12, 12, 18, 18)));

        assertEquals(List.of("A"), cell(graph.getMergeRectangles(), 0, 0).getText());
        assertEquals(List.of("B"), cell(graph.getMergeRectangles(), 0, 1).getText());
        assertEquals(List.of("C"), cell(graph.getMergeRectangles(), 1, 0).getText());
        assertEquals(List.of("D"), cell(graph.getMergeRectangles(), 1, 1).getText());
        assertTrue(cell(graph.getRectangles(), 0, 0).getText().isEmpty());
    }

    @Test
    void keepsSeparateLinesOfText() {
        TableGraph graph = TableFixtures.mergedLeftColumn();
        graph.prepare();

        binder.bind(graph, List.of(
                chunk("two", 2, 12, 8, 18),
                chunk("one", 2, 2, 8, 8)));

        assertEquals(List.of("one", "two"), cell(graph.getMergeRectangles(), 0, 0).getText());
    }

    @Test
    void joinsChunksOfOneLineWithSpaces() {
        TableGraph graph = TableFixtures.mergedTopRow();
        graph.prepare();

        binder.bind(graph, List.of(
                chunk("Hello", 2, 2, 8, 8),
                chunk("world", 12, 2, 18, 8)));

        assertEquals(List.of("Hello world"), cell(graph.getMergeRectangles(), 0, 0).getText());
    }

    @Test
    void usesFragmentCenterForOwnership() {
        TableGraph graph = TableFixtures.twoByTwo();
        graph.prepare();

        // Левый верхний угол в ячейке 0/0, но центр (14,14) — в ячейке 1/1.
        binder.bind(graph, List.of(chunk("A", 3, 3, 25, 25)));

        assertTrue(cell(graph.getMergeRectangles(), 0, 0).getText().isEmpty());
        assertEquals(List.of("A"), cell(graph.getMergeRectangles(), 1, 1).getText());
    }

    @Test
    void readsRotatedTextBottomUp() {
        TableGraph graph = TableFixtures.twoByTwo();
        graph.prepare();

        // Текст повёрнут на 90 градусов против часовой стрелки: читается снизу вверх.
        List<TextFragment> chars = List.of(
                rotated("a", 4, 8),
                rotated("l", 4, 6),
                rotated("p", 4, 4),
                rotated("h", 4, 2),
                rotated("a", 4, 0));

        binder.bind(graph, chars);

        TableCell cell = cell(graph.getMergeRectangles(), 0, 0);
        assertEquals(List.of("alpha"), cell.getText());
        assertEquals(90, cell.getTextOrientation());
    }

    @Test
    void readsRotatedLinesLeftToRight() {
        TableGraph graph = TableFixtures.twoByTwo();
        graph.prepare();

        // Две строки повёрнутого текста: левая читается первой, в каждой — снизу вверх.
        List<TextFragment> fragments = List.of(
                rotated("b", 2, 6),
                rotated("a", 2, 8),
                rotated("d", 6, 6),
                rotated("c", 6, 8));

        binder.bind(graph, fragments);

        assertEquals(List.of("ab", "cd"), cell(graph.getMergeRectangles(), 0, 0).getText());
    }

    @Test
    void leavesTextEmptyWhenCellHasNoText() {
        TableGraph graph = TableFixtures.twoByTwo();
        graph.prepare();

        binder.bind(graph, List.of());

        TableCell cell = cell(graph.getMergeRectangles(), 0, 0);
        assertTrue(cell.getText().isEmpty());
        assertEquals(0, cell.getTextOrientation());
    }

    private static TextFragment chunk(String text, float left, float top, float right, float bottom) {
        return new TextFragment(text, 0, left, top, right, bottom);
    }

    /** Фрагмент текста, повёрнутого на 90 градусов против часовой стрелки. */
    private static TextFragment rotated(String text, float left, float top) {
        return new TextFragment(text, 90, left, top, left + 2, top + 2);
    }

    private static TableCell cell(List<TableCell> cells, int row, int col) {
        return cells.stream()
                .filter(cell -> cell.getRow() == row && cell.getCol() == col)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Нет ячейки " + row + "/" + col));
    }
}

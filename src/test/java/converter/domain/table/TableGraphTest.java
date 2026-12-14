package converter.domain.table;

import converter.testsupport.TableFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TableGraphTest {

    @Test
    void buildsFourCellsForFullGrid() {
        TableGraph graph = TableFixtures.twoByTwo();

        graph.prepare();

        assertEquals(4, graph.getRectangles().size());
        assertEquals(4, graph.getMergeRectangles().size());
        assertTrue(graph.getRectangles().stream()
                .allMatch(cell -> cell.getXMerge() == 0 && cell.getYMerge() == 0));
    }

    @Test
    void completesFullGridWithMissingEdges() {
        TableGraph graph = TableFixtures.mergedTopRow();

        graph.prepare();

        // 3 вертикали и 3 горизонтали по 2 сегмента = 12 рёбер полной сетки
        assertEquals(12, graph.getFullEdges().size());
        assertEquals(6, graph.getEdges().size());
    }

    @Test
    void mergesTopRowWithoutVerticalSeparator() {
        TableGraph graph = TableFixtures.mergedTopRow();

        graph.prepare();

        assertEquals(4, graph.getRectangles().size());
        List<TableCell> merged = graph.getMergeRectangles();
        assertEquals(3, merged.size());

        TableCell anchor = cell(merged, 0, 0);
        assertEquals(1, anchor.getXMerge());
        assertEquals(0, anchor.getYMerge());
        // объединённая ячейка растянута на два столбца
        assertEquals(0f, anchor.getX1(), 0.001f);
        assertEquals(20f, anchor.getX3(), 0.001f);
        assertEquals(10f, anchor.getY3(), 0.001f);

        assertTrue(merged.stream().noneMatch(cell -> cell.getRow() == 0 && cell.getCol() == 1));
    }

    @Test
    void mergesLeftColumnWithoutHorizontalSeparator() {
        TableGraph graph = TableFixtures.mergedLeftColumn();

        graph.prepare();

        List<TableCell> merged = graph.getMergeRectangles();
        assertEquals(3, merged.size());

        TableCell anchor = cell(merged, 0, 0);
        assertEquals(0, anchor.getXMerge());
        assertEquals(1, anchor.getYMerge());
        assertEquals(20f, anchor.getY3(), 0.001f);
        assertTrue(merged.stream().noneMatch(cell -> cell.getRow() == 1 && cell.getCol() == 0));
    }

    @Test
    void assignsIndicesInReadingOrder() {
        TableGraph graph = TableFixtures.twoByTwo();

        graph.prepare();

        for (Edge edge : graph.getEdges()) {
            assertTrue(edge.getXIndex() >= 0);
            assertTrue(edge.getYIndex() >= 0);
        }
        List<Edge> edges = graph.getEdges();
        for (int i = 1; i < edges.size(); i++) {
            assertTrue(edges.get(i - 1).getYIndex() < edges.get(i).getYIndex());
        }
    }

    @Test
    void edgeLengthIsEuclidean() {
        Edge edge = new Edge(0, 0, 3, 4);

        assertEquals(5f, edge.getLength(), 0.001f);
    }

    @Test
    void remapCoordinatesKeepsUnknownValues() {
        TableGraph graph = new TableGraph();
        graph.addEdge(1, 2, 3, 4);

        graph.remapCoordinates(java.util.Map.of(3f, 30f), java.util.Map.of());

        Edge edge = graph.getEdges().get(0);
        assertEquals(1f, edge.getX1(), 0.001f);
        assertEquals(30f, edge.getX2(), 0.001f);
        assertEquals(4f, edge.getY2(), 0.001f);
    }

    @Test
    void marksSidesWithoutRealLinesInvisible() {
        TableGraph graph = new TableGraph();
        graph.addEdge(0, 0, 20, 0);
        graph.addEdge(0, 10, 20, 10);
        graph.addEdge(0, 20, 10, 20); // нижняя линия только под левой колонкой
        graph.addEdge(0, 0, 0, 20);
        graph.addEdge(10, 0, 10, 20);
        graph.addEdge(20, 0, 20, 20);

        graph.prepare();

        TableCell right = cell(graph.getMergeRectangles(), 1, 1);
        assertTrue(right.getBorders().top().visible());
        assertFalse(right.getBorders().bottom().visible());
        assertTrue(right.getBorders().left().visible());
    }

    @Test
    void marksWhiteLinesInvisible() {
        TableGraph graph = new TableGraph();
        graph.addEdge(0, 0, 10, 0, 1f, 0xFFFFFFFF);
        graph.addEdge(0, 10, 10, 10, 1f, 0xFFFFFFFF);
        graph.addEdge(0, 0, 0, 10, 1f, 0xFFFFFFFF);
        graph.addEdge(10, 0, 10, 10, 1f, 0xFFFFFFFF);

        graph.prepare();

        TableCell single = graph.getMergeRectangles().get(0);
        assertFalse(single.getBorders().top().visible());
        assertFalse(single.getBorders().bottom().visible());
    }

    @Test
    void computesBordersForArbitraryGridBox() {
        TableGraph graph = TableFixtures.twoByTwo();
        graph.prepare();

        CellBorders inside = graph.bordersFor(0, 0, 10, 10);
        assertTrue(inside.top().visible());
        assertTrue(inside.left().visible());

        CellBorders outside = graph.bordersFor(0, 30, 10, 40);
        assertFalse(outside.top().visible());
        assertFalse(outside.left().visible());
    }

    @Test
    void marksPartiallyDrawnSideInvisible() {
        TableGraph graph = new TableGraph();
        graph.addEdge(0, 0, 10, 0); // верхняя линия только над левой колонкой
        graph.addEdge(0, 10, 20, 10);
        graph.addEdge(0, 0, 0, 10);
        graph.addEdge(10, 0, 10, 10);
        graph.addEdge(20, 0, 20, 10);

        graph.prepare();

        assertFalse(graph.bordersFor(0, 0, 20, 10).top().visible());
        assertTrue(graph.bordersFor(0, 0, 10, 10).top().visible());
    }

    @Test
    void growsMergedCellOverCelllessArea() {
        TableGraph graph = TableFixtures.borderlessBottomArea();

        graph.prepare();

        TableCell big = cell(graph.getMergeRectangles(), 1, 1);
        assertEquals(2, big.getXMerge());
        assertEquals(1, big.getYMerge());
        assertEquals(10f, big.getX1(), 0.001f);
        assertEquals(30f, big.getX3(), 0.001f);
        assertEquals(0f, big.getY1(), 0.001f);
        assertEquals(20f, big.getY3(), 0.001f);
        assertTrue(graph.getMergeRectangles().stream()
                .noneMatch(cell -> cell.getRow() == 2 && cell.getCol() > 0));
    }

    @Test
    void boundsCoverAllMergeCells() {
        TableGraph graph = TableFixtures.mergedTopRow();
        graph.prepare();

        assertEquals(0f, graph.bounds().left(), 0.001f);
        assertEquals(0f, graph.bounds().top(), 0.001f);
        assertEquals(20f, graph.bounds().right(), 0.001f);
        assertEquals(20f, graph.bounds().bottom(), 0.001f);
    }

    private static TableCell cell(List<TableCell> cells, int row, int col) {
        return cells.stream()
                .filter(cell -> cell.getRow() == row && cell.getCol() == col)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Нет ячейки " + row + "/" + col));
    }
}

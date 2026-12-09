package converter.table;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TableGraphTest {

    @Test
    void buildsFourCellsForFullGrid() {
        TableGraph graph = GridFixtures.twoByTwo();

        graph.prepare();

        assertEquals(4, graph.getRectangles().size());
        assertEquals(4, graph.getMergeRectangles().size());
        assertTrue(graph.getRectangles().stream()
                .allMatch(cell -> cell.getXMerge() == 0 && cell.getYMerge() == 0));
    }

    @Test
    void completesFullGridWithMissingEdges() {
        TableGraph graph = GridFixtures.mergedTopRow();

        graph.prepare();

        // 3 вертикали и 3 горизонтали по 2 сегмента = 12 рёбер полной сетки
        assertEquals(12, graph.getFullEdges().size());
        assertEquals(6, graph.getEdges().size());
    }
    void mergesTopRowWithoutVerticalSeparator() {
        TableGraph graph = GridFixtures.mergedTopRow();

        graph.prepare();

        assertEquals(4, graph.getRectangles().size());
        List<Rectangle> merged = graph.getMergeRectangles();
        assertEquals(3, merged.size());

        Rectangle anchor = cell(merged, 0, 0);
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
        TableGraph graph = GridFixtures.mergedLeftColumn();

        graph.prepare();

        List<Rectangle> merged = graph.getMergeRectangles();
        assertEquals(3, merged.size());

        Rectangle anchor = cell(merged, 0, 0);
        assertEquals(0, anchor.getXMerge());
        assertEquals(1, anchor.getYMerge());
        assertEquals(20f, anchor.getY3(), 0.001f);
        assertTrue(merged.stream().noneMatch(cell -> cell.getRow() == 1 && cell.getCol() == 0));
    }

    @Test
    void assignsIndicesInReadingOrder() {
        TableGraph graph = GridFixtures.twoByTwo();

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

    private static Rectangle cell(List<Rectangle> cells, int row, int col) {
        return cells.stream()
                .filter(cell -> cell.getRow() == row && cell.getCol() == col)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Нет ячейки " + row + "/" + col));
    }
}

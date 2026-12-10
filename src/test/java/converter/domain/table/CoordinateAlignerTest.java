package converter.domain.table;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CoordinateAlignerTest {

    @Test
    void alignsCloseCoordinatesToAverage() {
        TableGraph first = new TableGraph();
        first.addEdge(10.0f, 0, 10.0f, 5);
        TableGraph second = new TableGraph();
        second.addEdge(10.4f, 0, 10.4f, 5);

        CoordinateAligner.align(List.of(first, second));

        assertEquals(10.2f, first.getEdges().get(0).getX1(), 0.001f);
        assertEquals(10.2f, second.getEdges().get(0).getX1(), 0.001f);
    }

    @Test
    void keepsDistantCoordinates() {
        TableGraph graph = new TableGraph();
        graph.addEdge(10.0f, 0, 20.0f, 0);

        CoordinateAligner.align(List.of(graph));

        assertEquals(10.0f, graph.getEdges().get(0).getX1(), 0.001f);
        assertEquals(20.0f, graph.getEdges().get(0).getX2(), 0.001f);
    }

    @Test
    void alignsBothAxes() {
        TableGraph graph = new TableGraph();
        graph.addEdge(10.0f, 30.0f, 10.0f, 30.4f);

        CoordinateAligner.align(List.of(graph));

        Edge edge = graph.getEdges().get(0);
        assertEquals(30.2f, edge.getY1(), 0.001f);
        assertEquals(30.2f, edge.getY2(), 0.001f);
    }
}

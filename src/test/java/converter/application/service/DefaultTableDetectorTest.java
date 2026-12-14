package converter.application.service;

import converter.domain.geometry.LineSegment;
import converter.domain.geometry.PageLines;
import converter.domain.table.Edge;
import converter.domain.table.TableGraph;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DefaultTableDetectorTest {

    private final DefaultTableDetector detector = new DefaultTableDetector();

    @Test
    void keepsDividerWhoseEndIsNotOnCrossingLine() {
        // К18 во from.pdf: вертикальный разделитель заканчивается внутри строки,
        // не пересекая горизонталь. Его концы тоже должны стать вершинами.
        PageLines lines = new PageLines(
                List.of(vertical(0, 0, 100), vertical(20, 0, 100), vertical(10, 20, 80)),
                List.of(horizontal(0, 0, 20), horizontal(100, 0, 20), horizontal(50, 0, 10)));

        List<TableGraph> tables = detector.detect(0, lines);

        assertEquals(1, tables.size());
        float dividerLength = 0f;
        for (Edge edge : tables.get(0).getEdges()) {
            boolean verticalEdge = Math.abs(edge.getY1() - edge.getY2()) > 0.01f;
            if (verticalEdge
                    && Math.abs(edge.getX1() - 10f) < 0.01f
                    && Math.abs(edge.getX2() - 10f) < 0.01f) {
                dividerLength += edge.getLength();
            }
        }
        assertEquals(60f, dividerLength, 0.01f);
    }

    private static LineSegment vertical(float x, float from, float to) {
        return new LineSegment(x, from, to, 1f, 0xFF000000);
    }

    private static LineSegment horizontal(float y, float from, float to) {
        return new LineSegment(y, from, to, 1f, 0xFF000000);
    }
}

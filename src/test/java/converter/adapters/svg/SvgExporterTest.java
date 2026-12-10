package converter.adapters.svg;

import converter.domain.table.Edge;
import converter.domain.table.TableCell;
import converter.domain.table.TableGraph;
import converter.testsupport.TableFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SvgExporterTest {

    private final SvgExporter exporter = new SvgExporter();

    @Test
    void rendersLinesAndVertices() {
        String svg = exporter.edgesSvg(List.of(new Edge(0, 0, 10, 0), new Edge(0, 0, 0, 10)));

        assertTrue(svg.startsWith("<svg"));
        assertTrue(svg.contains("<line"));
        assertEquals(2, count(svg, "<line"));
        assertEquals(3, count(svg, "<circle"));
    }

    @Test
    void rendersRectanglesWithLabels() {
        TableGraph graph = TableFixtures.twoByTwo();
        graph.prepare();
        List<TableCell> cells = graph.getRectangles();

        String svg = exporter.rectanglesSvg(cells);

        assertEquals(4, count(svg, "<rect x="));
        assertTrue(svg.contains("r0 c0"));
        assertTrue(svg.contains("r1 c1"));
    }

    @Test
    void emptyInputGivesPlaceholderSvg() {
        assertEquals("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"100\" height=\"100\"/>",
                exporter.edgesSvg(List.of()));
        assertEquals("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"100\" height=\"100\"/>",
                exporter.rectanglesSvg(List.of()));
    }

    private static int count(String text, String fragment) {
        int count = 0;
        int index = text.indexOf(fragment);
        while (index >= 0) {
            count++;
            index = text.indexOf(fragment, index + fragment.length());
        }
        return count;
    }
}

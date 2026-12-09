package converter.export;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import converter.table.TableGraph;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DocxExporterTest {

    @Test
    void writesTableWithoutMerges() throws IOException {
        XWPFDocument document = export(graph(true));

        assertEquals(1, document.getTables().size());
        XWPFTable table = document.getTables().get(0);
        assertEquals(2, table.getRows().size());
        assertEquals(2, table.getRow(0).getTableCells().size());
        assertEquals(2, table.getRow(1).getTableCells().size());
    }

    @Test
    void writesMergedRowAsSingleCell() throws IOException {
        XWPFDocument document = export(graph(false));

        XWPFTable table = document.getTables().get(0);
        assertEquals(1, table.getRow(0).getTableCells().size());
        assertEquals(2, table.getRow(1).getTableCells().size());
    }

    @Test
    void writesOneTablePerGraph() throws IOException {
        XWPFDocument document = export(graph(true), graph(false));

        assertEquals(2, document.getTables().size());
    }

    private static XWPFDocument export(TableGraph... graphs) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new DocxExporter().write(out, List.of(graphs));
        return new XWPFDocument(new ByteArrayInputStream(out.toByteArray()));
    }

    /** Сетка 2×2; при merged == false в верхнем ряду нет вертикального разделителя. */
    private static TableGraph graph(boolean merged) {
        TableGraph graph = new TableGraph();
        graph.addEdge(0, 0, 20, 0);
        graph.addEdge(0, 10, 20, 10);
        graph.addEdge(0, 20, 20, 20);
        graph.addEdge(0, 0, 0, 20);
        graph.addEdge(20, 0, 20, 20);
        if (merged) {
            graph.addEdge(10, 0, 10, 10);
        }
        graph.addEdge(10, 10, 10, 20);
        graph.prepare();
        return graph;
    }
}

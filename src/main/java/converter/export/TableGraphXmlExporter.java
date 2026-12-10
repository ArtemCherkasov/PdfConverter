package converter.export;

import converter.table.BorderSide;
import converter.table.CellBorders;
import converter.table.Edge;
import converter.table.Rectangle;
import converter.table.TableGraph;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Выгружает каждый {@link TableGraph} в XML: рёбра, полная сетка, ячейки и
 * ячейки с объединениями вместе с распознанным текстом.
 */
public final class TableGraphXmlExporter {

    private static final String HEADER = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n";

    /** Пишет по одному файлу table_N.xml на таблицу, возвращает список путей. */
    public List<Path> writeAll(List<TableGraph> tables, Path dir) throws IOException {
        List<Path> written = new ArrayList<>();
        for (int i = 0; i < tables.size(); i++) {
            Path target = dir.resolve(String.format("table_%d.xml", i + 1));
            Files.writeString(target, toXml(tables.get(i)));
            written.add(target);
        }
        return written;
    }

    public String toXml(TableGraph table) {
        StringBuilder xml = new StringBuilder(HEADER);
        xml.append(String.format(Locale.US, "<table page=\"%s\" edges=\"%d\" fullEdges=\"%d\">%n",
                table.getPageIndex() < 0 ? "" : String.valueOf(table.getPageIndex() + 1),
                table.getEdges().size(), table.getFullEdges().size()));

        xml.append("  <edges>\n");
        for (Edge edge : table.getEdges()) {
            appendEdge(xml, edge);
        }
        xml.append("  </edges>\n");

        xml.append("  <fullEdges>\n");
        for (Edge edge : table.getFullEdges()) {
            appendEdge(xml, edge);
        }
        xml.append("  </fullEdges>\n");

        xml.append("  <cells>\n");
        for (Rectangle rectangle : table.getRectangles()) {
            appendRectangle(xml, rectangle);
        }
        xml.append("  </cells>\n");

        xml.append("  <mergeCells>\n");
        for (Rectangle rectangle : table.getMergeRectangles()) {
            appendRectangle(xml, rectangle);
        }
        xml.append("  </mergeCells>\n");

        xml.append("</table>\n");
        return xml.toString();
    }

    private static void appendEdge(StringBuilder xml, Edge edge) {
        xml.append(String.format(Locale.US,
                "    <edge x1=\"%.2f\" y1=\"%.2f\" x2=\"%.2f\" y2=\"%.2f\" "
                + "length=\"%.2f\" xIndex=\"%d\" yIndex=\"%d\"/>%n",
                edge.getX1(), edge.getY1(), edge.getX2(), edge.getY2(),
                edge.getLength(), edge.getXIndex(), edge.getYIndex()));
    }

    private static void appendRectangle(StringBuilder xml, Rectangle rectangle) {
        xml.append(String.format(Locale.US,
                "    <cell row=\"%d\" col=\"%d\" xMerge=\"%d\" yMerge=\"%d\" "
                + "textOrientation=\"%d\" fontName=\"%s\" fontSize=\"%d\" fontColor=\"%s\" "
                + "align=\"%s\" verticalAlign=\"%s\">%n",
                rectangle.getRow(), rectangle.getCol(), rectangle.getXMerge(), rectangle.getYMerge(),
                rectangle.getTextOrientation(),
                escape(rectangle.getTextStyle().fontName()),
                rectangle.getTextStyle().pointSize(),
                escape(rectangle.getTextStyle().color()),
                rectangle.getTextAlignment(),
                rectangle.getVerticalAlignment()));
        CellBorders borders = rectangle.getBorders();
        xml.append(String.format(Locale.US, "      <border side=\"top\" %s/>%n", border(borders.top())));
        xml.append(String.format(Locale.US, "      <border side=\"right\" %s/>%n", border(borders.right())));
        xml.append(String.format(Locale.US, "      <border side=\"bottom\" %s/>%n", border(borders.bottom())));
        xml.append(String.format(Locale.US, "      <border side=\"left\" %s/>%n", border(borders.left())));
        for (String line : rectangle.getText()) {
            xml.append(String.format("      <line>%s</line>%n", escape(line)));
        }
        for (float[] point : rectangle.getPoints()) {
            xml.append(String.format(Locale.US,
                    "      <point x=\"%.2f\" y=\"%.2f\"/>%n", point[0], point[1]));
        }
        xml.append("    </cell>\n");
    }

    private static String border(BorderSide side) {
        if (side == null || !side.visible()) {
            return "visible=\"false\"";
        }
        return String.format(Locale.US, "visible=\"true\" width=\"%.2f\" color=\"%s\"",
                side.width(), escape(side.color()));
    }

    private static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}

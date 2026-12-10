package converter.table;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import converter.pdf.LineSegmentExtractor;
import converter.pdf.PageSegments;
import converter.pdf.StrokeSegment;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Поиск таблиц в PDF.
 *
 * Алгоритм:
 *  1. Для каждой страницы извлекаются вертикальные и горизонтальные сегменты
 *     (см. {@link LineSegmentExtractor}).
 *  2. Вершины — точки пересечения вертикальных и горизонтальных линий
 *     (с кластеризацией близких точек).
 *  3. Каждая линия режется по вершинам, соседние вершины соединяются ребром.
 *  4. Рёбра дедуплицируются, BFS по вершинам даёт связные компоненты.
 *  5. Каждая компонента не меньше MIN_VERTICES_PER_TABLE вершин — одна таблица.
 */
public final class TableCounter {

    private static final float VERTEX_TOLERANCE = 5.0f;
    private static final int MIN_VERTICES_PER_TABLE = 4;

    private final LineSegmentExtractor extractor = new LineSegmentExtractor();

    /** Найти все таблицы документа: каждая таблица — связная компонента графа линий. */
    public List<TableGraph> findTables(PDDocument pdf) throws IOException {
        List<TableGraph> tables = new ArrayList<>();
        for (int page = 0; page < pdf.getNumberOfPages(); page++) {
            tables.addAll(findTablesOnPage(pdf.getPage(page), page));
        }
        return tables;
    }

    private List<TableGraph> findTablesOnPage(PDPage page, int pageIndex) throws IOException {
        PageSegments segments = extractor.extractSegments(page);
        List<StrokeSegment> verticals = segments.verticals();
        List<StrokeSegment> horizontals = segments.horizontals();
        if (verticals.isEmpty() || horizontals.isEmpty()) {
            return List.of();
        }

        List<float[]> vertices = findUniqueVertices(verticals, horizontals);
        if (vertices.size() < MIN_VERTICES_PER_TABLE) {
            return List.of();
        }

        List<int[]> edgePairs = new ArrayList<>();
        Map<Long, StrokeSegment> styles = new HashMap<>();
        for (StrokeSegment vertical : verticals) {
            addEdgesAlongLine(edgePairs, styles, vertices, vertical, true);
        }
        for (StrokeSegment horizontal : horizontals) {
            addEdgesAlongLine(edgePairs, styles, vertices, horizontal, false);
        }
        edgePairs = deduplicateEdgePairs(edgePairs);

        List<List<Integer>> adjacency = buildAdjacency(vertices.size(), edgePairs);
        List<int[]> components = findComponents(vertices.size(), adjacency);

        return buildGraphs(components, edgePairs, styles, vertices, pageIndex);
    }

    private static List<List<Integer>> buildAdjacency(int vertexCount, List<int[]> edgePairs) {
        List<List<Integer>> adjacency = new ArrayList<>();
        for (int i = 0; i < vertexCount; i++) {
            adjacency.add(new ArrayList<>());
        }
        for (int[] pair : edgePairs) {
            adjacency.get(pair[0]).add(pair[1]);
            adjacency.get(pair[1]).add(pair[0]);
        }
        return adjacency;
    }

    /** BFS по графу; возвращает список компонент в виде {componentId, вершина...}. */
    private static List<int[]> findComponents(int vertexCount, List<List<Integer>> adjacency) {
        int[] componentId = new int[vertexCount];
        Arrays.fill(componentId, -1);
        List<int[]> components = new ArrayList<>();

        for (int start = 0; start < vertexCount; start++) {
            if (componentId[start] != -1) {
                continue;
            }
            int id = components.size();
            List<Integer> queue = new ArrayList<>();
            List<Integer> members = new ArrayList<>();
            queue.add(start);
            componentId[start] = id;
            for (int head = 0; head < queue.size(); head++) {
                int current = queue.get(head);
                members.add(current);
                for (int neighbour : adjacency.get(current)) {
                    if (componentId[neighbour] == -1) {
                        componentId[neighbour] = id;
                        queue.add(neighbour);
                    }
                }
            }
            int[] component = new int[members.size()];
            for (int i = 0; i < members.size(); i++) {
                component[i] = members.get(i);
            }
            components.add(component);
        }
        return components;
    }

    private static List<TableGraph> buildGraphs(List<int[]> components, List<int[]> edgePairs,
                                                Map<Long, StrokeSegment> styles,
                                                List<float[]> vertices, int pageIndex) {
        int[] componentOfVertex = new int[vertices.size()];
        Arrays.fill(componentOfVertex, -1);
        for (int componentIndex = 0; componentIndex < components.size(); componentIndex++) {
            for (int vertex : components.get(componentIndex)) {
                componentOfVertex[vertex] = componentIndex;
            }
        }

        List<TableGraph> tables = new ArrayList<>();
        for (int componentIndex = 0; componentIndex < components.size(); componentIndex++) {
            if (components.get(componentIndex).length < MIN_VERTICES_PER_TABLE) {
                continue;
            }
            TableGraph graph = new TableGraph();
            graph.setPageIndex(pageIndex);
            for (int[] pair : edgePairs) {
                if (componentOfVertex[pair[0]] == componentIndex
                        && componentOfVertex[pair[1]] == componentIndex) {
                    float[] first = vertices.get(pair[0]);
                    float[] second = vertices.get(pair[1]);
                    StrokeSegment style = styles.get(pairKey(pair[0], pair[1]));
                    if (style == null) {
                        graph.addEdge(first[0], first[1], second[0], second[1]);
                    } else {
                        graph.addEdge(first[0], first[1], second[0], second[1],
                                style.strokeWidth(), style.rgb());
                    }
                }
            }
            tables.add(graph);
        }
        return tables;
    }

    /**
     * Находит вершины линии и соединяет соседние пары рёбрами.
     *
     * @param line     сегмент вместе со стилем обводки
     * @param vertical true для вертикальной линии
     */
    private static void addEdgesAlongLine(List<int[]> edgePairs, Map<Long, StrokeSegment> styles,
                                          List<float[]> vertices, StrokeSegment line,
                                          boolean vertical) {
        float fixed = line.fixed();
        float low = line.start();
        float high = line.end();

        List<Integer> onLine = new ArrayList<>();
        for (int i = 0; i < vertices.size(); i++) {
            float[] point = vertices.get(i);
            float coordFixed = vertical ? point[0] : point[1];
            float coordAlong = vertical ? point[1] : point[0];
            if (Math.abs(coordFixed - fixed) <= VERTEX_TOLERANCE
                    && coordAlong >= low - VERTEX_TOLERANCE
                    && coordAlong <= high + VERTEX_TOLERANCE) {
                onLine.add(i);
            }
        }
        if (onLine.size() < 2) {
            return;
        }
        onLine.sort((a, b) -> {
            float[] first = vertices.get(a);
            float[] second = vertices.get(b);
            return vertical
                    ? Float.compare(first[1], second[1])
                    : Float.compare(first[0], second[0]);
        });
        for (int i = 0; i < onLine.size() - 1; i++) {
            int first = onLine.get(i);
            int second = onLine.get(i + 1);
            edgePairs.add(new int[]{first, second});
            styles.putIfAbsent(pairKey(first, second), line);
        }
    }

    /** Ключ неупорядоченной пары вершин. */
    private static long pairKey(int first, int second) {
        int low = Math.min(first, second);
        int high = Math.max(first, second);
        return ((long) low << 32) | (high & 0xFFFFFFFFL);
    }

    /** Дедупликация рёбер по неупорядоченной паре индексов вершин. */
    private static List<int[]> deduplicateEdgePairs(List<int[]> edgePairs) {
        List<int[]> unique = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (int[] pair : edgePairs) {
            int first = Math.min(pair[0], pair[1]);
            int second = Math.max(pair[0], pair[1]);
            if (first == second) {
                continue;
            }
            long key = ((long) first << 32) | (second & 0xFFFFFFFFL);
            if (seen.add(key)) {
                unique.add(new int[]{first, second});
            }
        }
        return unique;
    }

    /** Уникальные вершины: пересечения вертикалей и горизонталей с кластеризацией. */
    private static List<float[]> findUniqueVertices(List<StrokeSegment> verticals,
                                                    List<StrokeSegment> horizontals) {
        List<float[]> unique = new ArrayList<>();
        for (StrokeSegment vertical : verticals) {
            for (StrokeSegment horizontal : horizontals) {
                if (vertical.fixed() >= horizontal.start() - VERTEX_TOLERANCE
                        && vertical.fixed() <= horizontal.end() + VERTEX_TOLERANCE
                        && horizontal.fixed() >= vertical.start() - VERTEX_TOLERANCE
                        && horizontal.fixed() <= vertical.end() + VERTEX_TOLERANCE) {
                    addUnique(unique, vertical.fixed(), horizontal.fixed());
                }
            }
        }
        return unique;
    }

    private static void addUnique(List<float[]> vertices, float x, float y) {
        for (float[] vertex : vertices) {
            float dx = vertex[0] - x;
            float dy = vertex[1] - y;
            if (Math.sqrt(dx * dx + dy * dy) <= VERTEX_TOLERANCE) {
                return;
            }
        }
        vertices.add(new float[]{x, y});
    }
}

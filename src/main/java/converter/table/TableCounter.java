package converter.table;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import converter.pdf.LineSegmentExtractor;
import converter.pdf.PageSegments;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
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
            tables.addAll(findTablesOnPage(pdf.getPage(page)));
        }
        return tables;
    }

    private List<TableGraph> findTablesOnPage(PDPage page) throws IOException {
        PageSegments segments = extractor.extractSegments(page);
        List<float[]> verticals = segments.verticals();
        List<float[]> horizontals = segments.horizontals();
        if (verticals.isEmpty() || horizontals.isEmpty()) {
            return List.of();
        }

        List<float[]> vertices = findUniqueVertices(verticals, horizontals);
        if (vertices.size() < MIN_VERTICES_PER_TABLE) {
            return List.of();
        }

        List<int[]> edgePairs = new ArrayList<>();
        for (float[] vertical : verticals) {
            addEdgesAlongLine(edgePairs, vertices, vertical, true);
        }
        for (float[] horizontal : horizontals) {
            addEdgesAlongLine(edgePairs, vertices, horizontal, false);
        }
        edgePairs = deduplicateEdgePairs(edgePairs);

        List<List<Integer>> adjacency = buildAdjacency(vertices.size(), edgePairs);
        List<int[]> components = findComponents(vertices.size(), adjacency);

        return buildGraphs(components, edgePairs, vertices);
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
                                                List<float[]> vertices) {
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
            for (int[] pair : edgePairs) {
                if (componentOfVertex[pair[0]] == componentIndex
                        && componentOfVertex[pair[1]] == componentIndex) {
                    float[] first = vertices.get(pair[0]);
                    float[] second = vertices.get(pair[1]);
                    graph.addEdge(first[0], first[1], second[0], second[1]);
                }
            }
            tables.add(graph);
        }
        return tables;
    }

    /**
     * Находит вершины линии и соединяет соседние пары рёбрами.
     *
     * @param line     сегмент: вертикаль — {x, yMin, yMax}, горизонталь — {y, xMin, xMax}
     * @param vertical true для вертикальной линии
     */
    private static void addEdgesAlongLine(List<int[]> edgePairs, List<float[]> vertices,
                                          float[] line, boolean vertical) {
        float fixed = line[0];
        float low = line[1];
        float high = line[2];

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
            edgePairs.add(new int[]{onLine.get(i), onLine.get(i + 1)});
        }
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
    private static List<float[]> findUniqueVertices(List<float[]> verticals, List<float[]> horizontals) {
        List<float[]> unique = new ArrayList<>();
        for (float[] vertical : verticals) {
            for (float[] horizontal : horizontals) {
                if (vertical[0] >= horizontal[1] - VERTEX_TOLERANCE
                        && vertical[0] <= horizontal[2] + VERTEX_TOLERANCE
                        && horizontal[0] >= vertical[1] - VERTEX_TOLERANCE
                        && horizontal[0] <= vertical[2] + VERTEX_TOLERANCE) {
                    addUnique(unique, vertical[0], horizontal[0]);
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

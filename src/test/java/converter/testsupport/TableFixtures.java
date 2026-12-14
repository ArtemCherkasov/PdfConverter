package converter.testsupport;

import converter.domain.table.TableGraph;

/** Тестовые фигуры таблиц: сетка 2×2 из координат 0..20 с шагом 10. */
public final class TableFixtures {

    private TableFixtures() {
    }

    /** Полная сетка 2×2 без объединений. */
    public static TableGraph twoByTwo() {
        TableGraph graph = new TableGraph();
        addLines(graph, true, 0, 10, 20);
        addLines(graph, false, 0, 10, 20);
        return graph;
    }

    /** Сетка 2×2 без вертикального разделителя в верхнем ряду — верхний ряд объединён. */
    public static TableGraph mergedTopRow() {
        TableGraph graph = new TableGraph();
        graph.addEdge(0, 0, 20, 0);
        graph.addEdge(0, 10, 20, 10);
        graph.addEdge(0, 20, 20, 20);
        graph.addEdge(0, 0, 0, 20);
        graph.addEdge(20, 0, 20, 20);
        graph.addEdge(10, 10, 10, 20);
        return graph;
    }

    /** Сетка 2×2 без горизонтального разделителя в левом столбце — столбец объединён. */
    public static TableGraph mergedLeftColumn() {
        TableGraph graph = new TableGraph();
        graph.addEdge(0, 0, 20, 0);
        graph.addEdge(10, 10, 20, 10);
        graph.addEdge(0, 20, 20, 20);
        graph.addEdge(0, 0, 0, 20);
        graph.addEdge(10, 0, 10, 20);
        graph.addEdge(20, 0, 20, 20);
        return graph;
    }

    /**
     * Геометрия большой ячейки из from.pdf: нижняя правая часть без внутренних
     * линий, разделитель есть только в верхней строке.
     */
    public static TableGraph borderlessBottomArea() {
        TableGraph graph = new TableGraph();
        graph.addEdge(0, -10, 30, -10);
        graph.addEdge(0, 0, 30, 0);
        graph.addEdge(0, 10, 10, 10);
        graph.addEdge(0, 20, 10, 20);
        graph.addEdge(0, -10, 0, 20);
        graph.addEdge(10, -10, 10, 20);
        graph.addEdge(15, -10, 15, 0);
        graph.addEdge(20, -10, 20, 0);
        graph.addEdge(30, -10, 30, 20);
        return graph;
    }

    private static void addLines(TableGraph graph, boolean horizontal, float... coords) {
        for (float fixed : coords) {
            for (int i = 0; i < coords.length - 1; i++) {
                float from = coords[i];
                float to = coords[i + 1];
                if (horizontal) {
                    graph.addEdge(from, fixed, to, fixed);
                } else {
                    graph.addEdge(fixed, from, fixed, to);
                }
            }
        }
    }
}

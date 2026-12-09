package converter.table;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
/**
 * Граф таблицы: набор рёбер (отрезков линий) между вершинами одной связной
 * компоненты графа линий. Держит производные представления — полную сетку,
 * ячейки и ячейки с учтёнными объединениями.
 */
public final class TableGraph {

    /** Порядок «сверху вниз, затем слева направо». */
    private static final Comparator<Edge> BY_Y_THEN_X =
            Comparator.comparingDouble((Edge e) -> Math.min(e.getY1(), e.getY2()))
                    .thenComparingDouble(e -> Math.min(e.getX1(), e.getX2()));

    /** Порядок «слева направо, затем сверху вниз». */
    private static final Comparator<Edge> BY_X_THEN_Y =
            Comparator.comparingDouble((Edge e) -> Math.min(e.getX1(), e.getX2()))
                    .thenComparingDouble(e -> Math.min(e.getY1(), e.getY2()));

    private final List<Edge> edges = new ArrayList<>();
    private final List<Edge> fullEdges = new ArrayList<>();
    private List<Rectangle> rectangles = new ArrayList<>();
    private List<Rectangle> mergeRectangles = new ArrayList<>();
    private Set<Cell> absorbedCells = new HashSet<>();

    /** Добавить ребро по координатам концов. Длина вычисляется автоматически. */
    public void addEdge(float x1, float y1, float x2, float y2) {
        edges.add(new Edge(x1, y1, x2, y2));
    }

    /** Неизменяемый список рёбер таблицы. */
    public List<Edge> getEdges() {
        return Collections.unmodifiableList(edges);
    }

    /** Неизменяемый список рёбер полной (достроенной) сетки. */
    public List<Edge> getFullEdges() {
        return Collections.unmodifiableList(fullEdges);
    }

    /** Неизменяемый список ячеек сетки. */
    public List<Rectangle> getRectangles() {
        return Collections.unmodifiableList(rectangles);
    }

    /** Неизменяемый список ячеек с учтёнными объединениями. */
    public List<Rectangle> getMergeRectangles() {
        return Collections.unmodifiableList(mergeRectangles);
    }

    /**
     * Перестроить все рёбра, заменив координаты по картам xMap / yMap.
     * Если координаты нет в карте, она остаётся без изменений.
     */
    public void remapCoordinates(Map<Float, Float> xMap, Map<Float, Float> yMap) {
        List<Edge> old = new ArrayList<>(edges);
        edges.clear();
        fullEdges.clear();
        for (Edge edge : old) {
            float nx1 = xMap.getOrDefault(edge.getX1(), edge.getX1());
            float nx2 = xMap.getOrDefault(edge.getX2(), edge.getX2());
            float ny1 = yMap.getOrDefault(edge.getY1(), edge.getY1());
            float ny2 = yMap.getOrDefault(edge.getY2(), edge.getY2());
            edges.add(new Edge(nx1, ny1, nx2, ny2));
        }
    }

    /** Полный цикл постобработки графа: сетка → индексы → ячейки → объединения. */
    public void prepare() {
        buildFullTable();
        assignIndices();
        buildRectangles();
        computeMerges();
        buildMergeRectangles();
    }

    /**
     * Достраивает полную сетку таблицы: рёбра между всеми соседними
     * координатами X и Y.
     */
    public void buildFullTable() {
        fullEdges.clear();

        GridLines grid = GridLines.of(edges);
        if (grid.isEmpty()) {
            return;
        }

        // Горизонтальные рёбра: на каждом Y между соседними X.
        for (float y : grid.ys()) {
            for (int i = 0; i < grid.columns(); i++) {
                fullEdges.add(new Edge(grid.xs().get(i), y, grid.xs().get(i + 1), y));
            }
        }

        // Вертикальные рёбра: на каждом X между соседними Y.
        for (float x : grid.xs()) {
            for (int i = 0; i < grid.rows(); i++) {
                fullEdges.add(new Edge(x, grid.ys().get(i), x, grid.ys().get(i + 1)));
            }
        }
    }

    /**
     * Сортирует рёбра сверху вниз и слева направо и проставляет индексы:
     * xIndex — позиция в порядке слева направо, yIndex — сверху вниз.
     */
    public void assignIndices() {
        sortAndAssignIndices(edges);
        sortAndAssignIndices(fullEdges);
    }

    /** Строит ячейки сетки по реальным рёбрам. */
    public void buildRectangles() {
        rectangles = CellGridBuilder.build(GridLines.of(fullEdges), Separators.of(edges));
    }

    /** Определяет объединённые ячейки по отсутствию разделителей в реальных рёбрах. */
    public void computeMerges() {
        absorbedCells = MergeDetector.detect(rectangles, GridLines.of(fullEdges), Separators.of(edges));
    }

    /** Строит итоговые прямоугольники: объединённые растянуты, поглощённые убраны. */
    public void buildMergeRectangles() {
        mergeRectangles = MergeRectangleBuilder.build(rectangles, absorbedCells, GridLines.of(fullEdges));
    }

    private static void sortAndAssignIndices(List<Edge> list) {
        list.sort(BY_Y_THEN_X);
        for (int i = 0; i < list.size(); i++) {
            list.get(i).setYIndex(i);
        }

        List<Edge> byX = new ArrayList<>(list);
        byX.sort(BY_X_THEN_Y);
        for (int i = 0; i < byX.size(); i++) {
            byX.get(i).setXIndex(i);
        }
    }
}

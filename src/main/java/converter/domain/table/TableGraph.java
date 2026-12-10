package converter.domain.table;

import converter.domain.geometry.Box;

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
    private int pageIndex = -1;
    private static final float EDGE_TOLERANCE = 0.5f;
    /** Допустимый разрыв в покрытии стороны линиями, в пунктах. */
    private static final float COVER_TOLERANCE = 0.5f;

    private List<TableCell> cells = new ArrayList<>();
    private List<TableCell> mergeCells = new ArrayList<>();
    private Set<Cell> absorbedCells = new HashSet<>();

    /** Добавить ребро по координатам концов. Длина вычисляется автоматически. */
    public void addEdge(float x1, float y1, float x2, float y2) {
        edges.add(new Edge(x1, y1, x2, y2));
    }

    /** Добавить ребро вместе со стилем обводки (толщина и цвет). */
    public void addEdge(float x1, float y1, float x2, float y2, float strokeWidth, int rgb) {
        edges.add(new Edge(x1, y1, x2, y2, strokeWidth, rgb));
    }

    /** Номер страницы PDF (с нуля), на которой найдена таблица. */
    public int getPageIndex() {
        return pageIndex;
    }

    /** Задать номер страницы (0 — первая). */
    public void setPageIndex(int pageIndex) {
        this.pageIndex = pageIndex;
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
    public List<TableCell> getRectangles() {
        return Collections.unmodifiableList(cells);
    }

    /** Неизменяемый список ячеек с учтёнными объединениями. */
    public List<TableCell> getMergeRectangles() {
        return Collections.unmodifiableList(mergeCells);
    }

    /** Габарит таблицы по итоговым ячейкам или {@code null}, если ячеек нет. */
    public Box bounds() {
        if (mergeCells.isEmpty()) {
            return null;
        }
        float left = Float.MAX_VALUE;
        float top = Float.MAX_VALUE;
        float right = -Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        for (TableCell cell : mergeCells) {
            Box box = cell.bounds();
            left = Math.min(left, box.left());
            top = Math.min(top, box.top());
            right = Math.max(right, box.right());
            bottom = Math.max(bottom, box.bottom());
        }
        return new Box(left, top, right, bottom);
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
            edges.add(new Edge(nx1, ny1, nx2, ny2, edge.getStrokeWidth(), edge.getColorRgb()));
        }
    }

    /** Полный цикл постобработки графа: сетка → индексы → ячейки → объединения → рамки. */
    public void prepare() {
        buildFullTable();
        assignIndices();
        buildRectangles();
        computeMerges();
        buildMergeRectangles();
        computeBorders();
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
        cells = CellGridBuilder.build(GridLines.of(fullEdges), Separators.of(edges));
    }

    /** Определяет объединённые ячейки по отсутствию разделителей в реальных рёбрах. */
    public void computeMerges() {
        absorbedCells = MergeDetector.detect(cells, GridLines.of(fullEdges), Separators.of(edges));
    }

    /**
     * Постобработка ячеек: проставляет стиль и видимость рамок. Сторона считается
     * видимой, только если вдоль неё в исходнике есть реальная линия; внутренние
     * стороны, достроенные при объединении, и белые линии получают невидимую рамку.
     */
    public void computeBorders() {
        for (TableCell cell : cells) {
            cell.setBorders(bordersOf(cell));
        }
        for (TableCell cell : mergeCells) {
            cell.setBorders(bordersOf(cell));
        }
    }

    private CellBorders bordersOf(TableCell cell) {
        Box box = cell.bounds();
        return bordersFor(box.left(), box.top(), box.right(), box.bottom());
    }

    /**
     * Рамки для произвольного прямоугольника сетки: используется и для ячеек,
     * и для пустых участков, где в PDF нет полной ячейки, но линии есть.
     */
    public CellBorders bordersFor(float left, float top, float right, float bottom) {
        return new CellBorders(
                horizontalSide(top, left, right),
                verticalSide(right, top, bottom),
                horizontalSide(bottom, left, right),
                verticalSide(left, top, bottom));
    }

    private BorderSide horizontalSide(float y, float from, float to) {
        return side(true, y, from, to);
    }

    private BorderSide verticalSide(float x, float from, float to) {
        return side(false, x, from, to);
    }

    /**
     * Сторона видима, только если реальные линии покрывают её целиком: если
     * линия есть лишь на части стороны (например, у широкой объединённой ячейки
     * над числовыми колонками), в DOCX рисуем её невидимой.
     */
    private BorderSide side(boolean horizontal, float fixed, float from, float to) {
        List<float[]> intervals = new ArrayList<>();
        BorderSide style = BorderSide.NONE;
        float bestLength = -1;
        for (Edge edge : edges) {
            boolean isHorizontal = Math.abs(edge.getY1() - edge.getY2()) <= EDGE_TOLERANCE;
            if (isHorizontal != horizontal || edge.isInvisible()) {
                continue;
            }
            float edgeFixed = horizontal ? edge.getY1() : edge.getX1();
            if (Math.abs(edgeFixed - fixed) > EDGE_TOLERANCE) {
                continue;
            }
            float edgeFrom = horizontal
                    ? Math.min(edge.getX1(), edge.getX2())
                    : Math.min(edge.getY1(), edge.getY2());
            float edgeTo = horizontal
                    ? Math.max(edge.getX1(), edge.getX2())
                    : Math.max(edge.getY1(), edge.getY2());
            float start = Math.max(edgeFrom, from);
            float end = Math.min(edgeTo, to);
            if (end - start <= EDGE_TOLERANCE) {
                continue;
            }
            intervals.add(new float[]{start, end});
            if (end - start > bestLength) {
                bestLength = end - start;
                style = BorderSide.of(edge.getStrokeWidth(), edge.getColorHex());
            }
        }
        if (intervals.isEmpty()) {
            return BorderSide.NONE;
        }

        intervals.sort((a, b) -> Float.compare(a[0], b[0]));
        float covered = from;
        for (float[] interval : intervals) {
            if (interval[0] > covered + COVER_TOLERANCE) {
                return BorderSide.NONE;
            }
            covered = Math.max(covered, interval[1]);
            if (covered >= to - COVER_TOLERANCE) {
                return style;
            }
        }
        return BorderSide.NONE;
    }

    /** Строит итоговые прямоугольники: объединённые растянуты, поглощённые убраны. */
    public void buildMergeRectangles() {
        mergeCells = MergeRectangleBuilder.build(cells, absorbedCells, GridLines.of(fullEdges));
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

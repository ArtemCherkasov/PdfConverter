package converter.table;

/**
 * Ребро таблицы: координаты концов, евклидова длина и индексы, которые
 * проставляет {@link TableGraph#assignIndices()}.
 * Индекс -1 означает, что индексы ещё не назначены.
 */
public final class Edge {

    private final float x1;
    private final float y1;
    private final float x2;
    private final float y2;
    private final float length;

    private int xIndex = -1;
    private int yIndex = -1;

    public Edge(float x1, float y1, float x2, float y2) {
        this.x1 = x1;
        this.y1 = y1;
        this.x2 = x2;
        this.y2 = y2;
        float dx = x2 - x1;
        float dy = y2 - y1;
        this.length = (float) Math.sqrt(dx * dx + dy * dy);
    }

    /** Копия ребра без переноса индексов. */
    Edge(Edge other) {
        this(other.x1, other.y1, other.x2, other.y2);
    }

    public float getX1() { return x1; }
    public float getY1() { return y1; }
    public float getX2() { return x2; }
    public float getY2() { return y2; }
    public float getLength() { return length; }

    /** Позиция ребра в порядке слева направо. */
    public int getXIndex() { return xIndex; }

    /** Позиция ребра в порядке сверху вниз. */
    public int getYIndex() { return yIndex; }

    void setXIndex(int xIndex) { this.xIndex = xIndex; }
    void setYIndex(int yIndex) { this.yIndex = yIndex; }

    @Override
    public String toString() {
        return String.format("Edge[(%.2f,%.2f)-(%.2f,%.2f) len=%.2f xIndex=%d yIndex=%d]",
                x1, y1, x2, y2, length, xIndex, yIndex);
    }
}

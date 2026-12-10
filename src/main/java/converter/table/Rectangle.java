package converter.table;

import converter.text.TextAlignment;
import converter.text.TextStyle;
import converter.text.VerticalAlignment;

import java.util.List;

/**
 * Прямоугольник (ячейка таблицы). Точки хранятся по часовой стрелке:
 * левый верхний, правый верхний, правый нижний, левый нижний.
 *
 * {@code row} — номер ряда сверху вниз, {@code col} — номер столбца слева направо,
 * {@code xMerge}/{@code yMerge} — на сколько ячеек блок растянут вправо/вниз,
 * {@code textOrientation} — поворот текста в ячейке против часовой стрелки
 * в градусах (0, 90, 180, 270), {@code textStyle} — начертание текста,
 * {@code textAlignment}/{@code verticalAlignment} — выравнивание в ячейке.
 */
public final class Rectangle {

    private final float x1, y1;
    private final float x2, y2;
    private final float x3, y3;
    private final float x4, y4;

    private int row = -1;
    private int col = -1;
    private int xMerge = 0;
    private int yMerge = 0;
    private List<String> text = List.of();
    private int textOrientation = 0;
    private TextStyle textStyle = TextStyle.DEFAULT;
    private TextAlignment textAlignment = TextAlignment.LEFT;
    private VerticalAlignment verticalAlignment = VerticalAlignment.TOP;
    private CellBorders borders = CellBorders.NONE;

    Rectangle(float x1, float y1, float x2, float y2,
              float x3, float y3, float x4, float y4) {
        this.x1 = x1;
        this.y1 = y1;
        this.x2 = x2;
        this.y2 = y2;
        this.x3 = x3;
        this.y3 = y3;
        this.x4 = x4;
        this.y4 = y4;
    }

    /** Четыре точки прямоугольника: {{x1,y1},{x2,y2},{x3,y3},{x4,y4}}. */
    public float[][] getPoints() {
        return new float[][]{
            {x1, y1}, {x2, y2}, {x3, y3}, {x4, y4}
        };
    }

    public float getX1() { return x1; }
    public float getY1() { return y1; }
    public float getX2() { return x2; }
    public float getY2() { return y2; }
    public float getX3() { return x3; }
    public float getY3() { return y3; }
    public float getX4() { return x4; }
    public float getY4() { return y4; }

    public int getRow() { return row; }
    public int getCol() { return col; }
    public int getXMerge() { return xMerge; }
    public int getYMerge() { return yMerge; }
    /** Строки текста ячейки в порядке чтения; пустой список — текста нет. */
    public List<String> getText() { return text; }
    /** Поворот текста в ячейке против часовой стрелки в градусах. */
    public int getTextOrientation() { return textOrientation; }
    /** Начертание текста ячейки. */
    public TextStyle getTextStyle() { return textStyle; }
    /** Горизонтальное выравнивание текста в ячейке. */
    public TextAlignment getTextAlignment() { return textAlignment; }
    /** Вертикальное выравнивание текста в ячейке. */
    public VerticalAlignment getVerticalAlignment() { return verticalAlignment; }
    /** Стиль и видимость рамок ячейки. */
    public CellBorders getBorders() { return borders; }

    void setRow(int row) { this.row = row; }
    void setCol(int col) { this.col = col; }
    void setXMerge(int xMerge) { this.xMerge = xMerge; }
    void setYMerge(int yMerge) { this.yMerge = yMerge; }
    void setText(List<String> text) { this.text = List.copyOf(text); }
    void setTextOrientation(int textOrientation) { this.textOrientation = textOrientation; }
    void setTextStyle(TextStyle textStyle) { this.textStyle = textStyle; }
    void setTextAlignment(TextAlignment textAlignment) { this.textAlignment = textAlignment; }
    void setVerticalAlignment(VerticalAlignment verticalAlignment) {
        this.verticalAlignment = verticalAlignment;
    }
    void setBorders(CellBorders borders) { this.borders = borders; }

    /** Скопировать координаты и row/col, сохранив признаки объединения. */
    Rectangle expandedTo(float right, float bottom) {
        Rectangle result = new Rectangle(x1, y1, right, y1, right, bottom, x1, bottom);
        result.setRow(row);
        result.setCol(col);
        result.setXMerge(xMerge);
        result.setYMerge(yMerge);
        result.setText(text);
        result.setTextOrientation(textOrientation);
        result.setTextStyle(textStyle);
        result.setTextAlignment(textAlignment);
        result.setVerticalAlignment(verticalAlignment);
        result.setBorders(borders);
        return result;
    }

    @Override
    public String toString() {
        return String.format(
                "Rectangle[row=%d col=%d xMerge=%d yMerge=%d "
                + "(%.2f,%.2f)-(%.2f,%.2f)-(%.2f,%.2f)-(%.2f,%.2f)]",
                row, col, xMerge, yMerge, x1, y1, x2, y2, x3, y3, x4, y4);
    }
}

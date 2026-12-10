package converter.domain.text;

import converter.domain.geometry.Box;

/**
 * Фрагмент текста страницы PDF в координатах страницы с осью Y вниз.
 *
 * {@code orientation} — поворот текста против часовой стрелки в градусах
 * (0 — обычный горизонтальный текст, 90 — читается снизу вверх, 180, 270).
 */
public record TextFragment(String text, int orientation, Box bounds, TextStyle style) {

    public TextFragment {
        bounds = bounds == null ? Box.ZERO : bounds;
        style = style == null ? TextStyle.DEFAULT : style;
    }

    public TextFragment(String text, int orientation,
                        float left, float top, float right, float bottom, TextStyle style) {
        this(text, orientation, new Box(left, top, right, bottom), style);
    }

    public TextFragment(String text, int orientation,
                        float left, float top, float right, float bottom) {
        this(text, orientation, new Box(left, top, right, bottom), TextStyle.DEFAULT);
    }

    public float left() {
        return bounds.left();
    }

    public float top() {
        return bounds.top();
    }

    public float right() {
        return bounds.right();
    }

    public float bottom() {
        return bounds.bottom();
    }

    /**
     * Принадлежит ли фрагмент прямоугольнику с заданными границами: проверяется
     * только левая верхняя точка текстового поля — этого достаточно.
     */
    public boolean belongsTo(float minX, float minY, float maxX, float maxY) {
        return bounds.left() >= minX && bounds.left() <= maxX
                && bounds.top() >= minY && bounds.top() <= maxY;
    }

    /** Принадлежит ли фрагмент прямоугольнику. */
    public boolean belongsTo(Box box) {
        return belongsTo(box.left(), box.top(), box.right(), box.bottom());
    }
}

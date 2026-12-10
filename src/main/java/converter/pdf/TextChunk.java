package converter.pdf;

import converter.text.TextStyle;

/**
 * Фрагмент текста страницы PDF в координатах страницы с осью Y вниз
 * (той же системе, что у линий из {@link LineSegmentExtractor}).
 *
 * {@code orientation} — поворот текста против часовой стрелки в градусах
 * (0 — обычный горизонтальный текст, 90 — читается снизу вверх, 180, 270).
 */
public record TextChunk(String text, int orientation,
                        float left, float top, float right, float bottom,
                        TextStyle style) {

    public TextChunk(String text, int orientation,
                     float left, float top, float right, float bottom) {
        this(text, orientation, left, top, right, bottom, TextStyle.DEFAULT);
    }

    /**
     * Принадлежит ли фрагмент прямоугольнику с заданными границами: проверяется
     * только левая верхняя точка текстового поля — этого достаточно.
     */
    public boolean belongsTo(float minX, float minY, float maxX, float maxY) {
        return left >= minX && left <= maxX && top >= minY && top <= maxY;
    }
}

package converter.domain.text;

/**
 * Строка текста, собранная из посимвольных фрагментов PDF: сам текст, его
 * начертание, поворот и координаты в системе страницы (ось Y вниз).
 */
public record TextLine(String text, TextStyle style, int orientation,
                       float left, float top, float right, float bottom) {

    /** Толщина строки поперёк направления текста. */
    public float thickness() {
        boolean vertical = orientation == 90 || orientation == 270;
        return vertical ? right - left : bottom - top;
    }
}

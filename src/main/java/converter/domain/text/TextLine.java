package converter.domain.text;

import java.util.List;

/**
 * Строка текста, собранная из посимвольных фрагментов PDF: сам текст, его
 * начертание, поворот и координаты в системе страницы (ось Y вниз).
 * Дополнительно хранит обособленные фрагменты строки (колонки) с их
 * выравниванием.
 */
public record TextLine(String text, TextStyle style, int orientation,
                       float left, float top, float right, float bottom,
                       List<TextSegment> segments) {

    public TextLine {
        segments = segments == null ? List.of() : List.copyOf(segments);
    }

    /** Строка без разбиения на колонки: весь текст — один фрагмент. */
    public TextLine(String text, TextStyle style, int orientation,
                    float left, float top, float right, float bottom) {
        this(text, style, orientation, left, top, right, bottom,
                List.of(new TextSegment(text, left, top, right, bottom, TextAlignment.LEFT)));
    }

    /** Толщина строки поперёк направления текста. */
    public float thickness() {
        boolean vertical = orientation == 90 || orientation == 270;
        return vertical ? right - left : bottom - top;
    }
}

package converter.domain.text;

/**
 * Горизонтально обособленный фрагмент строки: часть строки между большими
 * пробелами (например, подпись слева и сумма справа). Хранит собственные
 * координаты и выравнивание внутри своей области.
 */
public record TextSegment(String text, float left, float top, float right, float bottom,
                          TextAlignment alignment) {

    public TextSegment {
        alignment = alignment == null ? TextAlignment.LEFT : alignment;
    }

    public TextSegment(String text, float left, float top, float right, float bottom) {
        this(text, left, top, right, bottom, TextAlignment.LEFT);
    }
}

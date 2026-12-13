package converter.domain.text;

/**
 * Горизонтально обособленный фрагмент строки: часть строки между большими
 * пробелами (например, подпись слева и сумма справа). Хранит собственные
 * координаты и выравнивание внутри своей области.
 *
 * {@code link} — адрес гиперссылки для всего фрагмента; {@code null}, если
 * фрагмент не является ссылкой.
 */
public record TextSegment(String text, float left, float top, float right, float bottom,
                          TextAlignment alignment, String link) {

    public TextSegment {
        alignment = alignment == null ? TextAlignment.LEFT : alignment;
        link = link == null || link.isBlank() ? null : link.strip();
    }

    public TextSegment(String text, float left, float top, float right, float bottom,
                       TextAlignment alignment) {
        this(text, left, top, right, bottom, alignment, null);
    }

    public TextSegment(String text, float left, float top, float right, float bottom) {
        this(text, left, top, right, bottom, TextAlignment.LEFT, null);
    }

    /** Копия фрагмента с адресом ссылки. */
    public TextSegment withLink(String value) {
        return new TextSegment(text, left, top, right, bottom, alignment, value);
    }
}

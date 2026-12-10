package converter.domain.table;

import converter.domain.text.TextAlignment;
import converter.domain.text.TextStyle;
import converter.domain.text.VerticalAlignment;

import java.util.List;

/**
 * Текст ячейки: строки в порядке чтения, поворот, начертание и выравнивание.
 * Одно значение на всю ячейку — ячейка меняет текст только целиком.
 */
public record CellText(List<String> lines, int orientation, TextStyle style,
                       TextAlignment horizontal, VerticalAlignment vertical) {

    public static final CellText EMPTY = new CellText(List.of(), 0, TextStyle.DEFAULT,
            TextAlignment.LEFT, VerticalAlignment.TOP);

    public CellText {
        lines = List.copyOf(lines);
        style = style == null ? TextStyle.DEFAULT : style;
        horizontal = horizontal == null ? TextAlignment.LEFT : horizontal;
        vertical = vertical == null ? VerticalAlignment.TOP : vertical;
    }
}

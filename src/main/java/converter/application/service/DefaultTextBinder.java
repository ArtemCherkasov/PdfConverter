package converter.application.service;

import converter.domain.geometry.Box;
import converter.domain.table.CellText;
import converter.domain.table.TableCell;
import converter.domain.table.TableGraph;
import converter.domain.text.TextAlignment;
import converter.domain.text.TextFragment;
import converter.domain.text.TextLine;
import converter.domain.text.TextLines;
import converter.domain.text.TextStyle;
import converter.domain.text.VerticalAlignment;
import converter.port.table.TextBinder;

import java.util.ArrayList;
import java.util.List;

/**
 * Проставляет в ячейки таблицы текст PDF: фрагмент попадает в ячейку, если его
 * левая верхняя точка лежит внутри неё. Фрагменты группируются в строки — каждая
 * строка ячейки в исходном PDF даёт отдельный элемент списка. Порядок строк и
 * символов зависит от поворота текста (0/90/180/270 градусов против часовой
 * стрелки), поворот и преобладающее начертание сохраняются в ячейке,
 * выравнивание вычисляется по положению текста внутри ячейки.
 */
public final class DefaultTextBinder implements TextBinder {

    private static final float ALIGN_TOLERANCE = 0.15f;

    @Override
    public void bind(TableGraph table, List<TextFragment> fragments) {
        for (TableCell cell : table.getMergeRectangles()) {
            bind(cell, fragments);
        }
    }

    private static void bind(TableCell cell, List<TextFragment> fragments) {
        List<TextFragment> inside = containing(cell, fragments);
        if (inside.isEmpty()) {
            return;
        }
        int orientation = dominantOrientation(inside);
        List<TextLine> lines = TextLines.group(inside, orientation);
        if (lines.isEmpty()) {
            return;
        }

        TextStyle style = TextLines.dominantStyle(inside);
        Box cellBounds = cell.bounds();
        float[] text = TextLines.bounds(inside);
        cell.applyText(new CellText(
                lines.stream().map(TextLine::text).toList(),
                orientation,
                style,
                horizontalAlignment(cellBounds, text, style.fontSize()),
                verticalAlignment(cellBounds, text, style.fontSize())));
    }

    private static List<TextFragment> containing(TableCell cell, List<TextFragment> fragments) {
        List<TextFragment> inside = new ArrayList<>();
        for (TextFragment fragment : fragments) {
            if (fragment.belongsTo(cell.bounds())) {
                inside.add(fragment);
            }
        }
        return inside;
    }

    /** Преобладающий поворот текста в ячейке: обычно все фрагменты повёрнуты одинаково. */
    private static int dominantOrientation(List<TextFragment> fragments) {
        int best = 0;
        int bestCount = -1;
        for (int orientation : new int[]{0, 90, 180, 270}) {
            int count = 0;
            for (TextFragment fragment : fragments) {
                if (fragment.orientation() == orientation) {
                    count++;
                }
            }
            if (count > bestCount) {
                best = orientation;
                bestCount = count;
            }
        }
        return best;
    }

    private static TextAlignment horizontalAlignment(Box cell, float[] text, float fontSize) {
        float width = cell.width();
        float leftGap = text[0] - cell.left();
        float rightGap = cell.right() - text[2];
        float tolerance = Math.max(width * ALIGN_TOLERANCE, fontSize * 0.5f);
        if (Math.abs(leftGap - rightGap) <= tolerance) {
            return TextAlignment.CENTER;
        }
        return leftGap > rightGap ? TextAlignment.RIGHT : TextAlignment.LEFT;
    }

    private static VerticalAlignment verticalAlignment(Box cell, float[] text, float fontSize) {
        float height = cell.height();
        float topGap = text[1] - cell.top();
        float bottomGap = cell.bottom() - text[3];
        float tolerance = Math.max(height * ALIGN_TOLERANCE, fontSize * 0.5f);
        if (Math.abs(topGap - bottomGap) <= tolerance) {
            return VerticalAlignment.CENTER;
        }
        return topGap > bottomGap ? VerticalAlignment.BOTTOM : VerticalAlignment.TOP;
    }
}

package converter.table;

import converter.pdf.TextChunk;
import converter.text.TextAlignment;
import converter.text.TextLine;
import converter.text.TextLines;
import converter.text.TextStyle;
import converter.text.VerticalAlignment;

import java.util.ArrayList;
import java.util.List;

/**
 * Проставляет в ячейки таблицы текст PDF: фрагмент попадает в ячейку, если его
 * левая верхняя точка лежит внутри неё. Фрагменты группируются в строки —
 * каждая строка ячейки в исходном PDF даёт отдельный элемент списка. Порядок
 * строк и символов зависит от поворота текста (0/90/180/270 градусов против
 * часовой стрелки), поворот и преобладающее начертание сохраняются в ячейке,
 * выравнивание вычисляется по положению текста внутри ячейки.
 */
public final class RectangleTextBinder {

    private static final float ALIGN_TOLERANCE = 0.15f;
    private RectangleTextBinder() {
    }

    /** Заполнить текст в итоговых ячейках таблицы (с учётом объединений). */
    public static void bind(TableGraph table, List<TextChunk> chunks) {
        for (Rectangle rectangle : table.getMergeRectangles()) {
            bind(rectangle, chunks);
        }
    }

    private static void bind(Rectangle rectangle, List<TextChunk> chunks) {
        List<TextChunk> inside = containing(rectangle, chunks);
        if (inside.isEmpty()) {
            return;
        }
        int orientation = dominantOrientation(inside);
        List<TextLine> lines = TextLines.group(inside, orientation);
        if (lines.isEmpty()) {
            return;
        }

        TextStyle style = TextLines.dominantStyle(inside);
        rectangle.setText(lines.stream().map(TextLine::text).toList());
        rectangle.setTextOrientation(orientation);
        rectangle.setTextStyle(style);

        float[] cell = bounds(rectangle);
        float[] text = TextLines.bounds(inside);
        rectangle.setTextAlignment(horizontalAlignment(cell, text, style.fontSize()));
        rectangle.setVerticalAlignment(verticalAlignment(cell, text, style.fontSize()));
    }

    private static List<TextChunk> containing(Rectangle rectangle, List<TextChunk> chunks) {
        float[] cell = bounds(rectangle);
        List<TextChunk> inside = new ArrayList<>();
        for (TextChunk chunk : chunks) {
            if (chunk.belongsTo(cell[0], cell[1], cell[2], cell[3])) {
                inside.add(chunk);
            }
        }
        return inside;
    }

    private static float[] bounds(Rectangle rectangle) {
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for (float[] point : rectangle.getPoints()) {
            minX = Math.min(minX, point[0]);
            minY = Math.min(minY, point[1]);
            maxX = Math.max(maxX, point[0]);
            maxY = Math.max(maxY, point[1]);
        }
        return new float[]{minX, minY, maxX, maxY};
    }

    /** Преобладающий поворот текста в ячейке: обычно все фрагменты повёрнуты одинаково. */
    private static int dominantOrientation(List<TextChunk> chunks) {
        int best = 0;
        int bestCount = -1;
        for (int orientation : new int[]{0, 90, 180, 270}) {
            int count = 0;
            for (TextChunk chunk : chunks) {
                if (chunk.orientation() == orientation) {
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

    private static TextAlignment horizontalAlignment(float[] cell, float[] text, float fontSize) {
        float width = cell[2] - cell[0];
        float leftGap = text[0] - cell[0];
        float rightGap = cell[2] - text[2];
        float tolerance = Math.max(width * ALIGN_TOLERANCE, fontSize * 0.5f);
        if (Math.abs(leftGap - rightGap) <= tolerance) {
            return TextAlignment.CENTER;
        }
        return leftGap > rightGap ? TextAlignment.RIGHT : TextAlignment.LEFT;
    }

    private static VerticalAlignment verticalAlignment(float[] cell, float[] text, float fontSize) {
        float height = cell[3] - cell[1];
        float topGap = text[1] - cell[1];
        float bottomGap = cell[3] - text[3];
        float tolerance = Math.max(height * ALIGN_TOLERANCE, fontSize * 0.5f);
        if (Math.abs(topGap - bottomGap) <= tolerance) {
            return VerticalAlignment.CENTER;
        }
        return topGap > bottomGap ? VerticalAlignment.BOTTOM : VerticalAlignment.TOP;
    }
}

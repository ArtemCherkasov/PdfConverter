package converter.domain.text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Собирает из посимвольных фрагментов строки текста: группирует фрагменты по
 * перпендикулярной координате, ставит символы в порядке чтения с учётом поворота
 * и расставляет пробелы по разрывам вдоль направления текста.
 */
public final class TextLines {

    private static final Comparator<TextFragment> BY_TOP_ASC =
            Comparator.comparingDouble(TextFragment::top);
    private static final Comparator<TextFragment> BY_LEFT_ASC =
            Comparator.comparingDouble(TextFragment::left);
    /** Разрыв больше этого числа толщин считается границей колонки внутри строки. */
    private static final float SEGMENT_GAP_FACTOR = 2.5f;

    private TextLines() {
    }

    /** Строки в порядке чтения для заданного поворота текста. */
    public static List<TextLine> group(List<TextFragment> fragments, int orientation) {
        List<TextFragment> sorted = new ArrayList<>();
        for (TextFragment chunk : fragments) {
            if (!chunk.text().isBlank()) {
                sorted.add(chunk);
            }
        }
        sorted.sort(lineOrder(orientation));

        List<List<TextFragment>> grouped = new ArrayList<>();
        List<TextFragment> current = null;
        TextFragment anchor = null;
        for (TextFragment chunk : sorted) {
            if (anchor == null || !sameLine(anchor, chunk, orientation)) {
                current = new ArrayList<>();
                grouped.add(current);
                anchor = chunk;
            }
            current.add(chunk);
        }

        List<TextLine> lines = new ArrayList<>();
        for (List<TextFragment> group : grouped) {
            group.sort(readingOrder(orientation));
            String text = join(group, orientation);
            if (text == null) {
                continue;
            }
            float[] bounds = bounds(group);
            lines.add(new TextLine(text, dominantStyle(group), orientation,
                    bounds[0], bounds[1], bounds[2], bounds[3], segments(group, orientation)));
        }
        return lines;
    }

    /** Общий габарит фрагментов: {left, top, right, bottom}. */
    public static float[] bounds(List<TextFragment> fragments) {
        float left = Float.MAX_VALUE;
        float top = Float.MAX_VALUE;
        float right = -Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        for (TextFragment chunk : fragments) {
            left = Math.min(left, chunk.left());
            top = Math.min(top, chunk.top());
            right = Math.max(right, chunk.right());
            bottom = Math.max(bottom, chunk.bottom());
        }
        return new float[]{left, top, right, bottom};
    }

    /** Начертание, которого в наборе фрагментов больше всего (по числу символов). */
    public static TextStyle dominantStyle(List<TextFragment> fragments) {
        Map<TextStyle, Integer> weights = new HashMap<>();
        for (TextFragment chunk : fragments) {
            TextStyle style = chunk.style() == null ? TextStyle.DEFAULT : chunk.style();
            weights.merge(style, Math.max(1, chunk.text().length()), Integer::sum);
        }
        TextStyle best = TextStyle.DEFAULT;
        int bestWeight = -1;
        for (Map.Entry<TextStyle, Integer> entry : weights.entrySet()) {
            if (entry.getValue() > bestWeight) {
                best = entry.getKey();
                bestWeight = entry.getValue();
            }
        }
        return best;
    }

    private static Comparator<TextFragment> lineOrder(int orientation) {
        return switch (orientation) {
            case 90, 270 -> BY_LEFT_ASC;
            case 180 -> BY_TOP_ASC.reversed();
            default -> BY_TOP_ASC;
        };
    }

    private static Comparator<TextFragment> readingOrder(int orientation) {
        return switch (orientation) {
            case 90 -> BY_TOP_ASC.reversed();
            case 180 -> BY_LEFT_ASC.reversed();
            case 270 -> BY_TOP_ASC;
            default -> BY_LEFT_ASC;
        };
    }

    private static boolean sameLine(TextFragment anchor, TextFragment chunk, int orientation) {
        boolean vertical = orientation == 90 || orientation == 270;
        float shift = vertical
                ? Math.abs(chunk.left() - anchor.left())
                : Math.abs(chunk.top() - anchor.top());
        return shift <= Math.max(thickness(anchor, orientation), thickness(chunk, orientation)) / 2.0f;
    }

    private static float thickness(TextFragment chunk, int orientation) {
        boolean vertical = orientation == 90 || orientation == 270;
        return vertical ? chunk.right() - chunk.left() : chunk.bottom() - chunk.top();
    }

    private static String join(List<TextFragment> line, int orientation) {
        StringBuilder text = new StringBuilder();
        TextFragment previous = null;
        for (TextFragment chunk : line) {
            String value = chunk.text().trim();
            if (value.isEmpty()) {
                continue;
            }
            if (previous != null && needsSpace(previous, chunk, orientation)) {
                text.append(' ');
            }
            text.append(value);
            previous = chunk;
        }
        return text.length() == 0 ? null : text.toString();
    }

    private static boolean needsSpace(TextFragment previous, TextFragment current, int orientation) {
        float thickness = Math.max(thickness(previous, orientation), thickness(current, orientation));
        return gap(previous, current, orientation) > thickness * 0.2f;
    }

    /** Разрыв вдоль направления текста между двумя фрагментами. */
    private static float gap(TextFragment previous, TextFragment current, int orientation) {
        return switch (orientation) {
            case 90 -> previous.top() - current.bottom();
            case 180 -> previous.left() - current.right();
            case 270 -> current.top() - previous.bottom();
            default -> current.left() - previous.right();
        };
    }

    /** Делит строку на колонки по большим разрывам и считает их габариты. */
    private static List<TextSegment> segments(List<TextFragment> line, int orientation) {
        List<TextSegment> segments = new ArrayList<>();
        List<TextFragment> current = new ArrayList<>();
        for (TextFragment chunk : line) {
            if (!current.isEmpty()
                    && isSegmentBreak(current.get(current.size() - 1), chunk, orientation)) {
                addSegment(segments, current, orientation);
                current = new ArrayList<>();
            }
            current.add(chunk);
        }
        if (!current.isEmpty()) {
            addSegment(segments, current, orientation);
        }
        return segments;
    }

    private static boolean isSegmentBreak(TextFragment previous, TextFragment current,
                                          int orientation) {
        float thickness = Math.max(1f,
                Math.max(thickness(previous, orientation), thickness(current, orientation)));
        return gap(previous, current, orientation) > thickness * SEGMENT_GAP_FACTOR;
    }

    private static void addSegment(List<TextSegment> segments, List<TextFragment> chunks,
                                   int orientation) {
        String text = join(chunks, orientation);
        if (text == null) {
            return;
        }
        float[] bounds = bounds(chunks);
        segments.add(new TextSegment(text, bounds[0], bounds[1], bounds[2], bounds[3]));
    }
}

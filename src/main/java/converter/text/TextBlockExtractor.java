package converter.text;

import converter.pdf.TextChunk;
import converter.table.Rectangle;
import converter.table.TableGraph;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Собирает текст вне таблиц в блоки-абзацы. Фрагменты, попавшие в габариты
 * таблиц, отбрасываются — их обрабатывает {@code RectangleTextBinder}.
 */
public final class TextBlockExtractor {

    private TextBlockExtractor() {
    }

    /** Блоки текста страницы в порядке чтения. */
    public static List<TextBlock> extract(int pageIndex, List<TextChunk> chunks,
                                          List<TableGraph> tables) {
        List<TextChunk> free = outsideTables(chunks, tables);
        if (free.isEmpty()) {
            return List.of();
        }

        List<TextBlock> blocks = new ArrayList<>();
        for (Map.Entry<Integer, List<TextChunk>> entry : byOrientation(free).entrySet()) {
            int orientation = entry.getKey();
            List<TextLine> lines = TextLines.group(entry.getValue(), orientation);
            List<TextLine> current = new ArrayList<>();
            for (TextLine line : lines) {
                if (!current.isEmpty() && !sameBlock(current.get(current.size() - 1), line, orientation)) {
                    blocks.add(toBlock(pageIndex, current, orientation));
                    current = new ArrayList<>();
                }
                current.add(line);
            }
            if (!current.isEmpty()) {
                blocks.add(toBlock(pageIndex, current, orientation));
            }
        }

        blocks.sort(Comparator.comparingDouble(TextBlock::getTop)
                .thenComparingDouble(TextBlock::getLeft));
        return blocks;
    }

    private static List<TextChunk> outsideTables(List<TextChunk> chunks, List<TableGraph> tables) {
        List<TextChunk> free = new ArrayList<>();
        for (TextChunk chunk : chunks) {
            boolean inTable = false;
            for (TableGraph table : tables) {
                float[] bounds = tableBounds(table);
                if (bounds != null && chunk.belongsTo(bounds[0], bounds[1], bounds[2], bounds[3])) {
                    inTable = true;
                    break;
                }
            }
            if (!inTable) {
                free.add(chunk);
            }
        }
        return free;
    }

    /** Габарит таблицы: {left, top, right, bottom} или null, если таблица пуста. */
    private static float[] tableBounds(TableGraph table) {
        List<Rectangle> blocks = table.getMergeRectangles();
        if (blocks.isEmpty()) {
            return null;
        }
        float left = Float.MAX_VALUE;
        float top = Float.MAX_VALUE;
        float right = -Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        for (Rectangle block : blocks) {
            for (float[] point : block.getPoints()) {
                left = Math.min(left, point[0]);
                top = Math.min(top, point[1]);
                right = Math.max(right, point[0]);
                bottom = Math.max(bottom, point[1]);
            }
        }
        return new float[]{left, top, right, bottom};
    }

    private static Map<Integer, List<TextChunk>> byOrientation(List<TextChunk> chunks) {
        Map<Integer, List<TextChunk>> groups = new LinkedHashMap<>();
        for (TextChunk chunk : chunks) {
            groups.computeIfAbsent(chunk.orientation(), key -> new ArrayList<>()).add(chunk);
        }
        return groups;
    }

    /** Соседние строки — один абзац, если совпадают начертание, отступ и межстрочный зазор. */
    private static boolean sameBlock(TextLine previous, TextLine current, int orientation) {
        if (!previous.style().equals(current.style())) {
            return false;
        }
        boolean vertical = orientation == 90 || orientation == 270;
        float shift = vertical
                ? Math.abs(current.top() - previous.top())
                : Math.abs(current.left() - previous.left());
        float size = Math.max(previous.style().fontSize(), current.style().fontSize());
        if (shift > Math.max(2.0f * size, previous.thickness())) {
            return false;
        }
        float gap = switch (orientation) {
            case 90 -> previous.left() - current.right();
            case 180 -> previous.right() - current.left();
            case 270 -> current.left() - previous.right();
            default -> current.top() - previous.bottom();
        };
        return gap <= 1.5f * Math.max(previous.style().fontSize(), current.style().fontSize());
    }

    private static TextBlock toBlock(int pageIndex, List<TextLine> lines, int orientation) {
        float left = Float.MAX_VALUE;
        float top = Float.MAX_VALUE;
        float right = -Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        for (TextLine line : lines) {
            left = Math.min(left, line.left());
            top = Math.min(top, line.top());
            right = Math.max(right, line.right());
            bottom = Math.max(bottom, line.bottom());
        }
        return new TextBlock(pageIndex, left, top, right, bottom, orientation,
                lines, lines.get(0).style());
    }
}

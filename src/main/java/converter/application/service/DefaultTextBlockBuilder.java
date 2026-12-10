package converter.application.service;

import converter.domain.geometry.Box;
import converter.domain.table.TableGraph;
import converter.domain.text.TextBlock;
import converter.domain.text.TextFragment;
import converter.domain.text.TextLine;
import converter.domain.text.TextLines;
import converter.port.text.TextBlockBuilder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Собирает текст вне таблиц в блоки-абзацы. Фрагменты, попавшие в габариты
 * таблиц, отбрасываются — их обрабатывает {@link DefaultTextBinder}.
 */
public final class DefaultTextBlockBuilder implements TextBlockBuilder {

    @Override
    public List<TextBlock> build(int pageIndex, List<TextFragment> fragments,
                                 List<TableGraph> tables) {
        List<TextFragment> free = outsideTables(fragments, tables);
        if (free.isEmpty()) {
            return List.of();
        }

        List<TextBlock> blocks = new ArrayList<>();
        for (Map.Entry<Integer, List<TextFragment>> entry : byOrientation(free).entrySet()) {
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

    private static List<TextFragment> outsideTables(List<TextFragment> fragments,
                                                    List<TableGraph> tables) {
        List<TextFragment> free = new ArrayList<>();
        for (TextFragment fragment : fragments) {
            boolean inTable = false;
            for (TableGraph table : tables) {
                Box bounds = table.bounds();
                if (bounds != null && fragment.belongsTo(bounds)) {
                    inTable = true;
                    break;
                }
            }
            if (!inTable) {
                free.add(fragment);
            }
        }
        return free;
    }

    private static Map<Integer, List<TextFragment>> byOrientation(List<TextFragment> fragments) {
        Map<Integer, List<TextFragment>> groups = new LinkedHashMap<>();
        for (TextFragment fragment : fragments) {
            groups.computeIfAbsent(fragment.orientation(), key -> new ArrayList<>()).add(fragment);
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

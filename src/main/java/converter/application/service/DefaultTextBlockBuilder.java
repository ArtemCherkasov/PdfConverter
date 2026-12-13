package converter.application.service;

import converter.domain.geometry.Box;
import converter.domain.table.TableCell;
import converter.domain.table.TableGraph;
import converter.domain.text.TextAlignment;
import converter.domain.text.TextBlock;
import converter.domain.text.TextFragment;
import converter.domain.text.TextLine;
import converter.domain.text.TextLines;
import converter.domain.text.TextSegment;
import converter.port.text.TextBlockBuilder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Собирает текст вне таблиц в блоки-абзацы. Фрагменты, попавшие в габариты
 * таблиц, отбрасываются — их обрабатывает {@link DefaultTextBinder}.
 *
 * Дополнительно определяет выравнивание колонок: если правые края фрагментов
 * совпадают у нескольких строк или с правым краем контента страницы, фрагмент
 * считается право-выровненным (так переносятся суммы из исходного PDF).
 */
public final class DefaultTextBlockBuilder implements TextBlockBuilder {

    @Override
    public List<TextBlock> build(int pageIndex, List<TextFragment> fragments,
                                 List<TableGraph> tables) {
        List<TextFragment> free = outsideTables(fragments, tables);
        if (free.isEmpty()) {
            return List.of();
        }

        List<BlockDraft> drafts = new ArrayList<>();
        for (Map.Entry<Integer, List<TextFragment>> entry : byOrientation(free).entrySet()) {
            int orientation = entry.getKey();
            List<TextLine> lines = TextLines.group(entry.getValue(), orientation);
            List<TextLine> current = new ArrayList<>();
            for (TextLine line : lines) {
                if (!current.isEmpty() && !sameBlock(current.get(current.size() - 1), line, orientation)) {
                    drafts.add(new BlockDraft(current, orientation));
                    current = new ArrayList<>();
                }
                current.add(line);
            }
            if (!current.isEmpty()) {
                drafts.add(new BlockDraft(current, orientation));
            }
        }

        PageEdges edges = PageEdges.of(drafts);
        List<TextBlock> blocks = new ArrayList<>();
        for (BlockDraft draft : drafts) {
            blocks.add(toBlock(pageIndex, draft, edges));
        }

        blocks.sort(Comparator.comparingDouble(TextBlock::getTop)
                .thenComparingDouble(TextBlock::getLeft));
        return blocks;
    }

    private static List<TextFragment> outsideTables(List<TextFragment> fragments,
                                                    List<TableGraph> tables) {
        List<TextFragment> free = new ArrayList<>();
        for (TextFragment fragment : fragments) {
            if (!insideAnyCell(fragment, tables)) {
                free.add(fragment);
            }
        }
        return free;
    }

    /**
     * Фрагмент считается табличным, только если он лежит внутри реальной ячейки.
     * В габаритах таблицы могут быть области без рамок и ячеек (например,
     * правая половина нижних строк) — их текст должен остаться свободным,
     * иначе он теряется.
     */
    private static boolean insideAnyCell(TextFragment fragment, List<TableGraph> tables) {
        for (TableGraph table : tables) {
            Box bounds = table.bounds();
            if (bounds == null || !fragment.belongsTo(bounds)) {
                continue;
            }
            for (TableCell cell : table.getMergeRectangles()) {
                if (fragment.belongsTo(cell.bounds())) {
                    return true;
                }
            }
        }
        return false;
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

    private static TextBlock toBlock(int pageIndex, BlockDraft draft, PageEdges edges) {
        List<TextLine> lines = new ArrayList<>();
        for (TextLine line : draft.lines()) {
            lines.add(align(line, edges));
        }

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
        return new TextBlock(pageIndex, left, top, right, bottom, draft.orientation(),
                lines, lines.get(0).style());
    }

    /** Проставляет фрагментам строки выравнивание по общим правым краям страницы. */
    private static TextLine align(TextLine line, PageEdges edges) {
        List<TextSegment> source = line.segments();
        List<TextSegment> segments = new ArrayList<>(source.size());
        for (int i = 0; i < source.size(); i++) {
            TextSegment segment = source.get(i);
            TextAlignment alignment = i > 0 && edges.isRightEdge(segment.right(), line.orientation())
                    ? TextAlignment.RIGHT
                    : TextAlignment.LEFT;
            segments.add(new TextSegment(segment.text(), segment.left(), segment.top(),
                    segment.right(), segment.bottom(), alignment));
        }
        return new TextLine(line.text(), line.style(), line.orientation(),
                line.left(), line.top(), line.right(), line.bottom(), segments);
    }

    /** Черновик абзаца до определения выравнивания. */
    private record BlockDraft(List<TextLine> lines, int orientation) {
        private BlockDraft {
            lines = List.copyOf(lines);
        }
    }

    /** Общие правые края сегментов на странице. */
    private static final class PageEdges {

        private final Map<Long, Integer> rightCounts = new HashMap<>();
        private float maxRight = -Float.MAX_VALUE;

        static PageEdges of(List<BlockDraft> drafts) {
            PageEdges edges = new PageEdges();
            for (BlockDraft draft : drafts) {
                for (TextLine line : draft.lines()) {
                    List<TextSegment> segments = line.segments();
                    for (int i = 0; i < segments.size(); i++) {
                        TextSegment segment = segments.get(i);
                        // Первый фрагмент строки — подпись колонки: его правый край
                        // не считаем общим краем значений (иначе случайные совпадения).
                        if (i == 0) {
                            continue;
                        }
                        edges.rightCounts.merge((long) Math.round(segment.right()), 1, Integer::sum);
                        edges.maxRight = Math.max(edges.maxRight, segment.right());
                    }
                }
            }
            return edges;
        }

        /** Правый край повторяется у нескольких сегментов или совпадает с краем контента. */
        boolean isRightEdge(float right, int orientation) {
            if (orientation == 90 || orientation == 270) {
                return false;
            }
            return rightCounts.getOrDefault((long) Math.round(right), 0) >= 2
                    || Math.abs(right - maxRight) <= 1.5f;
        }
    }
}

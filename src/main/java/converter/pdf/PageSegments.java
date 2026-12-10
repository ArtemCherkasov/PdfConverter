package converter.pdf;

import java.util.List;

/**
 * Линейные сегменты страницы в координатах страницы (ось Y направлена вниз):
 * вертикали и горизонтали вместе со стилем обводки.
 */
public record PageSegments(List<StrokeSegment> verticals, List<StrokeSegment> horizontals) {

    public boolean hasTableLines() {
        return !verticals.isEmpty() && !horizontals.isEmpty();
    }
}

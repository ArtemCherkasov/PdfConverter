package converter.pdf;

import java.util.List;

/**
 * Линейные сегменты страницы в координатах страницы (ось Y направлена вниз).
 * Вертикаль — {x, yTop, yBottom}, горизонталь — {y, xLeft, xRight}.
 */
public record PageSegments(List<float[]> verticals, List<float[]> horizontals) {

    public boolean hasTableLines() {
        return !verticals.isEmpty() && !horizontals.isEmpty();
    }
}

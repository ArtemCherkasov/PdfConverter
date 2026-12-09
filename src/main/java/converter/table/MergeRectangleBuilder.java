package converter.table;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Строит итоговый список прямоугольников: объединённые ячейки растягиваются до
 * координат крайней ячейки блока, поглощённые ячейки в результат не попадают.
 */
final class MergeRectangleBuilder {

    private MergeRectangleBuilder() {
    }

    static List<Rectangle> build(List<Rectangle> rectangles, Set<Cell> absorbed, GridLines grid) {
        List<Rectangle> result = new ArrayList<>();
        if (rectangles.isEmpty() || grid.isEmpty()) {
            return result;
        }

        for (Rectangle rectangle : rectangles) {
            if (absorbed.contains(new Cell(rectangle.getRow(), rectangle.getCol()))) {
                continue;
            }

            float right = rectangle.getX3();
            float bottom = rectangle.getY3();
            if (rectangle.getXMerge() > 0) {
                int index = Math.min(rectangle.getCol() + rectangle.getXMerge() + 1, grid.xs().size() - 1);
                if (index > rectangle.getCol()) {
                    right = grid.xs().get(index);
                }
            }
            if (rectangle.getYMerge() > 0) {
                int index = Math.min(rectangle.getRow() + rectangle.getYMerge() + 1, grid.ys().size() - 1);
                if (index > rectangle.getRow()) {
                    bottom = grid.ys().get(index);
                }
            }
            result.add(rectangle.expandedTo(right, bottom));
        }
        return result;
    }
}

package converter.adapters.docx;

import converter.domain.geometry.Box;
import converter.domain.page.PageContent;
import converter.domain.table.TableGraph;
import converter.domain.text.TextBlock;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Порядок размещения объектов на странице: сверху вниз, затем слева направо. */
final class DocxPageComposer {

    private DocxPageComposer() {
    }

    static List<DocxPageItem> items(PageContent page) {
        List<DocxPageItem> items = new ArrayList<>();
        for (TableGraph table : page.tables()) {
            items.add(new DocxPageItem(box(table), table, null));
        }
        for (TextBlock block : page.textBlocks()) {
            items.add(new DocxPageItem(new float[]{block.getLeft(), block.getTop(),
                    block.getRight(), block.getBottom()}, null, block));
        }
        items.sort(Comparator.comparingDouble((DocxPageItem item) -> item.box()[1])
                .thenComparingDouble(item -> item.box()[0]));
        return items;
    }

    /** Габарит таблицы по её итоговым ячейкам: {left, top, right, bottom}. */
    private static float[] box(TableGraph graph) {
        Box bounds = graph.bounds();
        if (bounds == null) {
            return new float[]{0, 0, 0, 0};
        }
        return new float[]{bounds.left(), bounds.top(), bounds.right(), bounds.bottom()};
    }
}

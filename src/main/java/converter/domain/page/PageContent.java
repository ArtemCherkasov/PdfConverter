package converter.domain.page;

import converter.domain.geometry.PageGeometry;
import converter.domain.image.PageImage;
import converter.domain.table.TableGraph;
import converter.domain.text.TextBlock;

import java.util.List;

/** Содержимое одной страницы документа: геометрия, таблицы, текст и картинки. */
public record PageContent(int index, PageGeometry geometry,
                          List<TableGraph> tables, List<TextBlock> textBlocks,
                          List<PageImage> images) {

    public PageContent {
        tables = List.copyOf(tables);
        textBlocks = List.copyOf(textBlocks);
        images = List.copyOf(images);
    }
}

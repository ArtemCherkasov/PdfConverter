package converter.domain.page;

import converter.domain.geometry.PageGeometry;
import converter.domain.image.PageImage;
import converter.domain.table.TableGraph;
import converter.domain.text.TextBlock;

import java.util.List;

/** Содержимое одной страницы документа: геометрия, таблицы, текст, картинки и колонтитулы. */
public record PageContent(int index, PageGeometry geometry,
                          List<TableGraph> tables, List<TextBlock> textBlocks,
                          List<PageImage> images, PageDecor decor) {

    public PageContent {
        tables = List.copyOf(tables);
        textBlocks = List.copyOf(textBlocks);
        images = List.copyOf(images);
        decor = decor == null ? PageDecor.EMPTY : decor;
    }

    public PageContent(int index, PageGeometry geometry, List<TableGraph> tables,
                       List<TextBlock> textBlocks, List<PageImage> images) {
        this(index, geometry, tables, textBlocks, images, PageDecor.EMPTY);
    }
}

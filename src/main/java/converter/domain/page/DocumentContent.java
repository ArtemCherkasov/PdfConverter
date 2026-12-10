package converter.domain.page;

import converter.domain.geometry.PageGeometry;
import converter.domain.image.PageImage;
import converter.domain.table.TableGraph;
import converter.domain.text.TextBlock;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Документ целиком: страницы с привязанным к ним содержимым и плоские списки
 * в исходном порядке. Группировка по страницам выполняется только здесь, чтобы
 * все экспортёры видели одинаковую раскладку.
 */
public record DocumentContent(Path source,
                              List<PageContent> pages,
                              List<TableGraph> tables,
                              List<TextBlock> textBlocks,
                              List<PageImage> images) {

    public DocumentContent {
        pages = List.copyOf(pages);
        tables = List.copyOf(tables);
        textBlocks = List.copyOf(textBlocks);
        images = List.copyOf(images);
    }

    /**
     * Собирает модель документа из плоских списков. Правила группировки:
     * таблица с индексом -1 попадает на первую страницу, блоки и картинки —
     * строго на свою; отсутствующая геометрия заменяется A4; плоские списки
     * сохраняют исходный порядок.
     */
    public static DocumentContent fromFlat(Path source, List<PageGeometry> layouts,
                                           List<TableGraph> tables, List<TextBlock> textBlocks,
                                           List<PageImage> images) {
        int contentPages = 0;
        for (TableGraph table : tables) {
            contentPages = Math.max(contentPages, table.getPageIndex() + 1);
        }
        for (TextBlock block : textBlocks) {
            contentPages = Math.max(contentPages, block.getPageIndex() + 1);
        }
        for (PageImage image : images) {
            contentPages = Math.max(contentPages, image.pageIndex() + 1);
        }
        if (!tables.isEmpty() || !textBlocks.isEmpty() || !images.isEmpty()) {
            contentPages = Math.max(contentPages, 1);
        }

        int pageCount = Math.max(layouts.size(), contentPages);
        List<PageContent> pages = new ArrayList<>();
        for (int page = 0; page < pageCount; page++) {
            PageGeometry geometry = page < layouts.size() ? layouts.get(page) : PageGeometry.A4;
            pages.add(new PageContent(page, geometry,
                    tablesOnPage(tables, page),
                    blocksOnPage(textBlocks, page),
                    imagesOnPage(images, page)));
        }
        return new DocumentContent(source, pages, tables, textBlocks, images);
    }

    private static List<TableGraph> tablesOnPage(List<TableGraph> tables, int page) {
        List<TableGraph> result = new ArrayList<>();
        for (TableGraph table : tables) {
            // Таблица без известной страницы попадает на первую.
            if (Math.max(table.getPageIndex(), 0) == page) {
                result.add(table);
            }
        }
        return result;
    }

    private static List<TextBlock> blocksOnPage(List<TextBlock> blocks, int page) {
        List<TextBlock> result = new ArrayList<>();
        for (TextBlock block : blocks) {
            if (block.getPageIndex() == page) {
                result.add(block);
            }
        }
        return result;
    }

    private static List<PageImage> imagesOnPage(List<PageImage> images, int page) {
        List<PageImage> result = new ArrayList<>();
        for (PageImage image : images) {
            if (image.pageIndex() == page) {
                result.add(image);
            }
        }
        return result;
    }
}

package converter.application.service;

import converter.domain.table.TableGraph;
import converter.domain.text.Numbering;
import converter.domain.text.TextAlignment;
import converter.domain.text.TextBlock;
import converter.domain.text.TextFragment;
import converter.domain.text.TextLine;
import converter.domain.text.TextSegment;
import converter.domain.text.TextStyle;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultTextBlockBuilderTest {

    private static final TextStyle STYLE = new TextStyle("Arial", 10f, false, false);

    private final DefaultTextBlockBuilder builder = new DefaultTextBlockBuilder();

    @Test
    void skipsTextInsideTables() {
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("inside", 5, 5, 15, 8, 0),
                chunk("outside", 100, 5, 140, 8, 0)), List.of(table()));

        assertEquals(1, blocks.size());
        assertEquals(List.of("outside"), blocks.get(0).getText());
    }

    @Test
    void keepsTextOutsideTableBoundsAsFreeText() {
        // Внизу таблицы нет линий и ячеек — текст под её габаритом остаётся свободным.
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("cell", 2, 2, 8, 6, 0),
                chunk("below", 2, 24, 19, 28, 0)), List.of(partialTable()));

        assertEquals(1, blocks.size());
        assertEquals(List.of("below"), blocks.get(0).getText());
    }

    @Test
    void mergesTextInBorderlessAreaIntoTableCell() {
        // Справа снизу линий нет, но это часть большой объединённой ячейки:
        // текст не должен теряться как свободный — его забирает ячейка таблицы.
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("cell", 2, 2, 8, 6, 0),
                chunk("borderless", 12, 14, 19, 18, 0)), List.of(partialTable()));

        assertEquals(0, blocks.size());
    }

    @Test
    void groupsLinesOfOneParagraphIntoBlock() {
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("Hello", 10, 10, 40, 18, 0),
                chunk("world", 10, 22, 40, 30, 0)), List.of());

        assertEquals(1, blocks.size());
        assertEquals(List.of("Hello", "world"), blocks.get(0).getText());
        assertEquals(STYLE, blocks.get(0).getStyle());
        assertEquals(0, blocks.get(0).getTextOrientation());
    }

    @Test
    void keepsRotatedTextAsRotatedBlock() {
        List<TextBlock> blocks = builder.build(0, List.of(
                new TextFragment("vertical", 90, 30, 10, 38, 50, STYLE)), List.of());

        assertEquals(1, blocks.size());
        assertEquals(90, blocks.get(0).getTextOrientation());
        assertTrue(blocks.get(0).getText().contains("vertical"));
    }

    @Test
    void marksSegmentsWithSharedRightEdgeAsRightAligned() {
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("Label", 10, 10, 40, 18, 0),
                chunk("10", 100, 10, 140, 18, 0),
                chunk("Longer", 10, 22, 60, 30, 0),
                chunk("20", 100, 22, 140, 30, 0)), List.of());

        assertEquals(1, blocks.size());
        List<TextLine> lines = blocks.get(0).getLines();
        assertEquals(2, lines.size());

        List<TextSegment> first = lines.get(0).segments();
        assertEquals(2, first.size());
        assertEquals(TextAlignment.LEFT, first.get(0).alignment());
        assertEquals(TextAlignment.RIGHT, first.get(1).alignment());
        assertEquals("10", first.get(1).text());

        assertEquals(TextAlignment.RIGHT, lines.get(1).segments().get(1).alignment());
    }

    @Test
    void keepsSingleSegmentLeftAligned() {
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("Title", 200, 10, 260, 18, 0)), List.of());

        List<TextSegment> segments = blocks.get(0).getLines().get(0).segments();
        assertEquals(1, segments.size());
        assertEquals(TextAlignment.LEFT, segments.get(0).alignment());
    }

    @Test
    void separatesBlocksWithDifferentStyle() {
        TextStyle bold = new TextStyle("Arial", 12f, true, false);
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("Plain", 10, 10, 40, 18, 0),
                chunk("Bold", 10, 22, 40, 30, 0, bold)), List.of());

        assertEquals(2, blocks.size());
        assertEquals(List.of("Plain"), blocks.get(0).getText());
        assertEquals(List.of("Bold"), blocks.get(1).getText());
        assertTrue(blocks.get(1).getStyle().bold());
    }

    @Test
    void readsColumnsSequentiallyWithoutGluing() {
        List<TextFragment> fragments = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) {
            float top = i * 10f;
            fragments.add(chunk("Left" + i, 10, top, 80, top + 8, 0));
            fragments.add(chunk("Right" + i, 100, top, 170, top + 8, 0));
        }

        List<TextBlock> blocks = builder.build(0, fragments, List.of());

        assertEquals(2, blocks.size());
        assertEquals(List.of("Left0", "Left1", "Left2", "Left3", "Left4"),
                blocks.get(0).getText());
        assertEquals(List.of("Right0", "Right1", "Right2", "Right3", "Right4"),
                blocks.get(1).getText());
    }

    @Test
    void readsShortSideBySideFragmentsAsOneFlow() {
        // Две строки в две колонки — это ещё не колонки, а строка из двух фрагментов.
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("Слева", 10, 10, 80, 18, 0),
                chunk("Справа", 100, 10, 170, 18, 0),
                chunk("Слева2", 10, 22, 80, 30, 0),
                chunk("Справа2", 100, 22, 170, 30, 0)), List.of());

        assertEquals(1, blocks.size());
        assertEquals(List.of("Слева Справа", "Слева2 Справа2"), blocks.get(0).getText());
    }

    @Test
    void startsNewBlockAtNumberedHeading() {
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("Введение", 10, 10, 60, 18, 0),
                chunk("3.3.2.1. Пожар", 10, 22, 80, 30, 0),
                chunk("Тело абзаца", 10, 34, 90, 42, 0)), List.of());

        assertEquals(2, blocks.size());
        assertEquals(List.of("Введение"), blocks.get(0).getText());
        assertEquals(List.of("Пожар", "Тело абзаца"), blocks.get(1).getText());
        Numbering numbering = blocks.get(1).getLines().get(0).numbering();
        assertNotNull(numbering);
        assertEquals(List.of(3, 3, 2, 1), numbering.values());
    }

    @Test
    void stripsBulletMarkerIntoNumbering() {
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("■ Первый пункт списка", 10, 10, 150, 18, 0)), List.of());

        assertEquals(1, blocks.size());
        assertEquals(List.of("Первый пункт списка"), blocks.get(0).getText());
        Numbering numbering = blocks.get(0).getLines().get(0).numbering();
        assertNotNull(numbering);
        assertTrue(numbering.bullet());
    }

    @Test
    void readsSmallLocalColumnsInOrder() {
        // Локальный блок в подвале страницы в четыре колонки: как «КОНТАКТЫ».
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("0530", 10, 100, 40, 108, 0),
                chunk("текст1", 10, 112, 80, 120, 0),
                chunk("8 (495)", 100, 100, 140, 108, 0),
                chunk("текст2", 100, 112, 140, 120, 0),
                chunk("КОНТАКТЫ", 160, 90, 200, 98, 0),
                chunk("8 (800)", 160, 100, 200, 108, 0),
                chunk("текст3", 160, 112, 200, 120, 0),
                chunk("www", 220, 100, 250, 108, 0)), List.of());

        List<String> text = blocks.stream().flatMap(block -> block.getText().stream()).toList();
        assertEquals(List.of("0530", "текст1", "8 (495)", "текст2",
                "КОНТАКТЫ", "8 (800)", "текст3", "www"), text);
    }

    @Test
    void keepsNumberedReferenceInsideParagraph() {
        // «п. 7.5.2.2. Правил;» — ссылка на пункт, а не заголовок.
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("в порядке, предусмотренном п.", 10, 10, 200, 18, 0),
                chunk("7.5.2.2. Правил;", 10, 22, 80, 30, 0)), List.of());

        assertEquals(1, blocks.size());
    }

    @Test
    void startsNewBlockAtScreamingHeadingAndLabel() {
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("ОБЩИЕ ПОЛОЖЕНИЯ", 10, 10, 120, 18, 0),
                chunk("Первый абзац", 10, 22, 100, 30, 0),
                chunk("Примечание:", 10, 34, 70, 42, 0),
                chunk("Второй абзац", 10, 46, 100, 54, 0)), List.of());

        assertEquals(2, blocks.size());
        assertEquals(List.of("ОБЩИЕ ПОЛОЖЕНИЯ", "Первый абзац"), blocks.get(0).getText());
        assertEquals(List.of("Примечание:", "Второй абзац"), blocks.get(1).getText());
    }

    @Test
    void startsNewBlockWhenVerticalGapExceedsLineHeight() {
        // Кегль 10: прежний порог 1.5 * fontSize = 15 склеил бы строки,
        // а высота строки (8) — нет.
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("Первая строка", 10, 10, 100, 18, 0),
                chunk("Вторая строка", 10, 27, 100, 35, 0)), List.of());

        assertEquals(2, blocks.size());
    }

    @Test
    void keepsNarrowSubheadingAsOwnBlock() {
        List<TextBlock> blocks = builder.build(0, List.of(
                chunk("Основной текст строки.", 10, 10, 210, 18, 0),
                chunk("Подзаголовок.", 10, 22, 60, 30, 0),
                chunk("Продолжение текста", 10, 34, 200, 42, 0)), List.of());

        assertEquals(3, blocks.size());
        assertEquals(List.of("Основной текст строки."), blocks.get(0).getText());
        assertEquals(List.of("Подзаголовок."), blocks.get(1).getText());
        assertEquals(List.of("Продолжение текста"), blocks.get(2).getText());
    }

    @Test
    void keepsSegmentLinksInBlocks() {
        TextFragment mail = new TextFragment("test@test.ru", 0, 10, 10, 100, 18)
                .withLink("mailto:test@test.ru");

        List<TextBlock> blocks = builder.build(0, List.of(mail), List.of());

        assertEquals("mailto:test@test.ru",
                blocks.get(0).getLines().get(0).segments().get(0).link());
    }

    private static TextFragment chunk(String text, float left, float top, float right, float bottom,
                                      int orientation) {
        return new TextFragment(text, orientation, left, top, right, bottom, STYLE);
    }

    private static TextFragment chunk(String text, float left, float top, float right, float bottom,
                                      int orientation, TextStyle style) {
        return new TextFragment(text, orientation, left, top, right, bottom, style);
    }

    /** Таблица, у которой правая нижняя область не покрыта ячейками. */
    static TableGraph partialTable() {
        TableGraph graph = new TableGraph();
        graph.addEdge(0, 0, 20, 0);
        graph.addEdge(0, 10, 10, 10);
        graph.addEdge(0, 20, 10, 20);
        graph.addEdge(0, 0, 0, 20);
        graph.addEdge(10, 0, 10, 20);
        graph.prepare();
        return graph;
    }

    /** Таблица 2×2 в координатах 0..20. */
    static TableGraph table() {
        TableGraph graph = new TableGraph();
        graph.addEdge(0, 0, 20, 0);
        graph.addEdge(0, 10, 20, 10);
        graph.addEdge(0, 20, 20, 20);
        graph.addEdge(0, 0, 0, 20);
        graph.addEdge(10, 0, 10, 20);
        graph.addEdge(20, 0, 20, 20);
        graph.prepare();
        return graph;
    }
}

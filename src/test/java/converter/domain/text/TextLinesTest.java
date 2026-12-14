package converter.domain.text;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TextLinesTest {

    @Test
    void keepsLinesWithOverlappingBoundsApart() {
        // Две строки с перекрывающимися габаритами (крупный кегль рядом с мелким),
        // но с разными базовыми линиями, не должны склеиваться в одну.
        TextFragment header = new TextFragment("Header", 0, 400, 0, 480, 8);
        TextFragment demo = new TextFragment("Demo", 0, 10, 3, 100, 15);

        List<TextLine> lines = TextLines.group(List.of(header, demo), 0);

        assertEquals(2, lines.size());
        assertEquals("Header", lines.get(0).text());
        assertEquals("Demo", lines.get(1).text());
    }

    @Test
    void splitsColumnsByVerticalGutter() {
        List<TextFragment> fragments = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) {
            float top = i * 10f;
            fragments.add(new TextFragment("left", 0, 10, top, 80, top + 8));
            fragments.add(new TextFragment("right", 0, 100, top, 170, top + 8));
        }

        List<TextLine> lines = TextLines.group(fragments, 0);

        assertEquals(5, lines.size());
        for (TextLine line : lines) {
            assertEquals(2, line.segments().size());
        }
    }

    @Test
    void joinsFragmentsOnSameBaseline() {
        TextFragment small = new TextFragment("small", 0, 10, 2, 40, 10);
        TextFragment large = new TextFragment("large", 0, 45, 0, 90, 10);

        List<TextLine> lines = TextLines.group(List.of(large, small), 0);

        assertEquals(1, lines.size());
        assertEquals("small large", lines.get(0).text());
    }

    @Test
    void detectsUrlAndEmailAsSeparateLinkedSegments() {
        List<TextFragment> fragments = List.of(
                new TextFragment("См.", 0, 10, 2, 30, 10),
                new TextFragment("https://www.rgs.ru/pravila", 0, 34, 2, 130, 10),
                new TextFragment("и", 0, 134, 2, 140, 10),
                new TextFragment("test@test.ru", 0, 144, 2, 200, 10));

        List<TextLine> lines = TextLines.group(fragments, 0);

        assertEquals(1, lines.size());
        List<TextSegment> segments = lines.get(0).segments();
        assertEquals(4, segments.size());
        assertEquals("https://www.rgs.ru/pravila", segments.get(1).text());
        assertEquals("https://www.rgs.ru/pravila", segments.get(1).link());
        assertEquals("mailto:test@test.ru", segments.get(3).link());
    }

    @Test
    void splitsSegmentIntoStyledSpans() {
        TextStyle bold = new TextStyle("Arial", 8f, true, false);
        TextFragment label = new TextFragment("Пожар:", 0, 10, 10, 40, 18, bold);
        TextFragment rest = new TextFragment("огонь", 0, 44, 10, 70, 18, TextStyle.DEFAULT);

        List<TextLine> lines = TextLines.group(List.of(label, rest), 0);

        assertEquals(1, lines.size());
        List<TextSpan> spans = lines.get(0).segments().get(0).spans();
        assertEquals(2, spans.size());
        assertEquals(bold, spans.get(0).style());
        assertEquals("Пожар:", spans.get(0).text().strip());
        assertEquals(TextStyle.DEFAULT, spans.get(1).style());
        assertEquals("огонь", spans.get(1).text());
    }

    @Test
    void keepsAnnotationLinkOverDetectedOne() {
        TextFragment fragment = new TextFragment("www.rgs.ru", 0, 10, 2, 80, 10)
                .withLink("http://www.rgs.ru/");

        List<TextLine> lines = TextLines.group(List.of(fragment), 0);

        assertEquals("http://www.rgs.ru/", lines.get(0).segments().get(0).link());
    }
}

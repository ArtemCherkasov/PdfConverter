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
}

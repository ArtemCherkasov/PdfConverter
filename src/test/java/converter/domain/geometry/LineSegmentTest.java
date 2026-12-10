package converter.domain.geometry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LineSegmentTest {

    @Test
    void formatsColorAsHex() {
        assertEquals("#FF0000", new LineSegment(0, 0, 10, 1f, 0xFFFF0000).colorHex());
        assertEquals("#000000", new LineSegment(0, 0, 10, 1f, 0xFF000000).colorHex());
    }

    @Test
    void treatsWhiteAsInvisible() {
        assertTrue(new LineSegment(0, 0, 10, 1f, 0xFFFFFFFF).invisible());
        assertFalse(new LineSegment(0, 0, 10, 1f, 0xFF000000).invisible());
    }
}

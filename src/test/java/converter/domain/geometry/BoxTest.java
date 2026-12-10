package converter.domain.geometry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoxTest {

    @Test
    void computesWidthAndHeight() {
        Box box = new Box(10, 20, 40, 70);

        assertEquals(30f, box.width(), 0.001f);
        assertEquals(50f, box.height(), 0.001f);
    }

    @Test
    void containsPointInsideBounds() {
        Box box = new Box(0, 0, 10, 10);

        assertTrue(box.contains(5, 5));
        assertTrue(box.contains(0, 0));
        assertTrue(box.contains(10, 10));
        assertFalse(box.contains(-1, 5));
        assertFalse(box.contains(11, 5));
    }

    @Test
    void unionCoversBothBoxes() {
        Box union = new Box(10, 10, 20, 20).union(new Box(5, 15, 30, 25));

        assertEquals(new Box(5, 10, 30, 25), union);
    }

    @Test
    void cornersClockwiseFromTopLeft() {
        Point[] corners = new Box(1, 2, 3, 4).corners();

        assertEquals(new Point(1, 2), corners[0]);
        assertEquals(new Point(3, 2), corners[1]);
        assertEquals(new Point(3, 4), corners[2]);
        assertEquals(new Point(1, 4), corners[3]);
    }

    @Test
    void zeroIsEmpty() {
        assertEquals(0f, Box.ZERO.width(), 0.001f);
        assertEquals(0f, Box.ZERO.height(), 0.001f);
    }
}

package converter.domain.geometry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PageGeometryTest {

    @Test
    void detectsOrientation() {
        assertTrue(new PageGeometry(842, 595).landscape());
        assertFalse(new PageGeometry(595, 842).landscape());
        assertFalse(new PageGeometry(500, 500).landscape());
    }

    @Test
    void a4IsPortrait() {
        assertEquals(595f, PageGeometry.A4.widthPoints(), 0.001f);
        assertEquals(842f, PageGeometry.A4.heightPoints(), 0.001f);
        assertFalse(PageGeometry.A4.landscape());
    }
}

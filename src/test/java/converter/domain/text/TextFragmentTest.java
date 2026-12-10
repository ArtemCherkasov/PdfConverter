package converter.domain.text;

import converter.domain.geometry.Box;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextFragmentTest {

    @Test
    void legacyConstructorBuildsBoundsAndDefaultStyle() {
        TextFragment fragment = new TextFragment("x", 0, 1, 2, 3, 4);

        assertEquals(new Box(1, 2, 3, 4), fragment.bounds());
        assertEquals(TextStyle.DEFAULT, fragment.style());
        assertEquals(1f, fragment.left(), 0.001f);
        assertEquals(4f, fragment.bottom(), 0.001f);
    }

    @Test
    void belongsToUsesOnlyTopLeftPoint() {
        TextFragment fragment = new TextFragment("x", 0, 5, 5, 100, 100);

        assertTrue(fragment.belongsTo(0, 0, 10, 10));
        assertFalse(fragment.belongsTo(6, 6, 10, 10));
        assertTrue(fragment.belongsTo(new Box(0, 0, 10, 10)));
        assertFalse(fragment.belongsTo(new Box(0, 0, 4, 4)));
    }
}

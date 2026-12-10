package converter.adapters.pdfbox;

import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfFontIdentityTest {

    @Test
    void mapsStandardFontToWordFamily() {
        PdfFontIdentity identity = PdfFontIdentity.of(
                new PDType1Font(Standard14Fonts.FontName.HELVETICA));

        assertEquals("Arial", identity.name());
        assertFalse(identity.bold());
        assertFalse(identity.italic());
    }

    @Test
    void detectsBoldAndItalicFromFontName() {
        PdfFontIdentity bold = PdfFontIdentity.of(
                new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD));
        PdfFontIdentity italic = PdfFontIdentity.of(
                new PDType1Font(Standard14Fonts.FontName.HELVETICA_OBLIQUE));

        assertTrue(bold.bold());
        assertTrue(italic.italic());
    }
}

package converter.adapters.pdfbox;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FontNamesTest {

    @Test
    void replacesGenericSubsetNamesWithSansSerif() {
        assertEquals("Arial", FontNames.clean("CIDFont+F1"));
        assertEquals("Arial", FontNames.clean("F2"));
        assertEquals("Arial", FontNames.clean("C2_0"));
    }

    @Test
    void keepsKnownFamilies() {
        assertEquals("Calibri", FontNames.clean("Calibri-Bold"));
        assertEquals("Arial", FontNames.clean("ABCDEF+ArialMT"));
        assertEquals("Times New Roman", FontNames.clean("ABCDEF+TimesNewRomanPSMT"));
        assertEquals("Arial Narrow", FontNames.clean("EX_CFF_Arial_Narrow"));
        assertEquals("Arial Narrow", FontNames.clean("EX_CFF_Arial_NarrowBoldIta"));
        assertEquals("Webdings", FontNames.clean("EX_CFF_Webdings"));
    }
}

package converter.cli;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Настройка логирования CLI: PDFBox на битых встроенных шрифтах печатает
 * многостраничные stack trace'ы, которые выглядят как падение, хотя страница
 * обрабатывается дальше. В CLI они не нужны.
 */
public final class Logging {

    private Logging() {
    }

    public static void quietPdfBox() {
        // PDFBox 3 логирует через JUL: на битых встроенных шрифтах печатает
        // многостраничные stack trace'ы, похожие на падение.
        Logger.getLogger("").setLevel(Level.OFF);
        Logger.getLogger("org.apache.pdfbox").setLevel(Level.OFF);
        Logger.getLogger("org.apache.fontbox").setLevel(Level.OFF);
    }
}

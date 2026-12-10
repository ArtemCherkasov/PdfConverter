package converter.adapters.pdfbox;

import converter.port.input.PdfDocumentReader;
import converter.port.input.PdfDocumentReaderFactory;
import org.apache.pdfbox.Loader;

import java.io.IOException;
import java.nio.file.Path;

/** Открывает PDF через PDFBox. */
public final class PdfBoxDocumentReaderFactory implements PdfDocumentReaderFactory {

    @Override
    public PdfDocumentReader open(Path pdf) throws IOException {
        return new PdfBoxDocumentReader(Loader.loadPDF(pdf.toFile()));
    }
}

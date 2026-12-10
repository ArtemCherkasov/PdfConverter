package converter.adapters.pdfbox;

import converter.port.input.PageContentExtractor;
import converter.port.input.PdfDocumentReader;
import org.apache.pdfbox.pdmodel.PDDocument;

import java.io.IOException;

/** Открытый PDF-документ PDFBox. */
public final class PdfBoxDocumentReader implements PdfDocumentReader {

    private final PDDocument document;

    public PdfBoxDocumentReader(PDDocument document) {
        this.document = document;
    }

    @Override
    public int pageCount() {
        return document.getNumberOfPages();
    }

    @Override
    public PageContentExtractor page(int index) {
        return new PdfBoxPageContentExtractor(document, document.getPage(index), index);
    }

    @Override
    public void close() throws IOException {
        document.close();
    }
}

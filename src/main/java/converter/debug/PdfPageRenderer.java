package converter.debug;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Path;

/**
 * Отладочная утилита: рендерит страницы PDF в PNG.
 *
 * Запуск: java -cp ... debug.converter.PdfPageRenderer [pdf] [каталог вывода]
 */
public final class PdfPageRenderer {

    private static final float SCALE = 2f;

    private PdfPageRenderer() {
    }

    public static void main(String[] args) throws Exception {
        Path pdfPath = args.length > 0 ? Path.of(args[0]) : Path.of("tmp", "losss.pdf");
        Path outputDir = args.length > 1 ? Path.of(args[1]) : pdfPath.getParent();
        String baseName = pdfPath.getFileName().toString().replaceFirst("\\.pdf$", "");

        try (PDDocument document = Loader.loadPDF(pdfPath.toFile())) {
            PDFRenderer renderer = new PDFRenderer(document);
            for (int page = 0; page < document.getNumberOfPages(); page++) {
                BufferedImage image = renderer.renderImage(page, SCALE);
                Path target = outputDir.resolve(baseName + "_page_" + (page + 1) + ".png");
                ImageIO.write(image, "PNG", target.toFile());
                System.out.println("Страница " + (page + 1) + " → " + target);
            }
        }
    }
}

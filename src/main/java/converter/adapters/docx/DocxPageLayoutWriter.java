package converter.adapters.docx;

import converter.domain.geometry.PageGeometry;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STPageOrientation;

import java.math.BigInteger;

/** Размер, ориентация и поля секции DOCX по геометрии страницы PDF. */
final class DocxPageLayoutWriter {

    private DocxPageLayoutWriter() {
    }

    static void applyPageLayout(CTSectPr section, PageGeometry layout) {
        CTPageSz size = section.isSetPgSz() ? section.getPgSz() : section.addNewPgSz();
        size.setW(BigInteger.valueOf(Math.round(layout.widthPoints() * DocxUnits.POINTS_TO_TWIPS)));
        size.setH(BigInteger.valueOf(Math.round(layout.heightPoints() * DocxUnits.POINTS_TO_TWIPS)));
        size.setOrient(layout.landscape() ? STPageOrientation.LANDSCAPE : STPageOrientation.PORTRAIT);

        // Нулевые поля: координаты PDF совпадают с координатами страницы.
        CTPageMar margins = section.isSetPgMar() ? section.getPgMar() : section.addNewPgMar();
        margins.setLeft(BigInteger.ZERO);
        margins.setRight(BigInteger.ZERO);
        margins.setTop(BigInteger.ZERO);
        margins.setBottom(BigInteger.ZERO);
        margins.setHeader(BigInteger.ZERO);
        margins.setFooter(BigInteger.ZERO);
        margins.setGutter(BigInteger.ZERO);
    }
}

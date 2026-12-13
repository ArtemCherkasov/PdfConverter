package converter.adapters.docx;

/** Перевод пунктов PDF в twips DOCX и общие константы вёрстки. */
final class DocxUnits {

    static final int TABLE_WIDTH_TWIPS = 9360;
    static final int POINTS_TO_TWIPS = 20;
    /** Отступ текста от левой/правой границы ячейки: 3.6 pt из PDF, в twips. */
    static final int CELL_TEXT_INSET_TWIPS = 72;
    /** Минимальный межстрочный интервал абзаца, иначе Word округляет его до нуля. */
    static final float MIN_LINE_HEIGHT = 1f;

    private DocxUnits() {
    }

    /** Пункты PDF → twips DOCX. */
    static int toTwips(float points) {
        return Math.round(points * POINTS_TO_TWIPS);
    }
}

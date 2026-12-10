package converter.adapters.docx;

/** Перевод пунктов PDF в twips DOCX и общие константы вёрстки. */
final class DocxUnits {

    /** 100% в пятидесятых долях процента. */
    static final int TABLE_WIDTH_PERCENT = 5000;
    static final int TABLE_WIDTH_TWIPS = 9360;
    static final int POINTS_TO_TWIPS = 20;
    /** Минимальный межстрочный интервал абзаца, иначе Word округляет его до нуля. */
    static final float MIN_LINE_HEIGHT = 1f;

    private DocxUnits() {
    }

    /** Пункты PDF → twips DOCX. */
    static int toTwips(float points) {
        return Math.round(points * POINTS_TO_TWIPS);
    }
}

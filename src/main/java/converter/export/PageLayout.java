package converter.export;

/**
 * Размер страницы исходного PDF в пунктах (1/72 дюйма) и её ориентация.
 */
public record PageLayout(float widthPoints, float heightPoints) {

    public boolean landscape() {
        return widthPoints > heightPoints;
    }
}

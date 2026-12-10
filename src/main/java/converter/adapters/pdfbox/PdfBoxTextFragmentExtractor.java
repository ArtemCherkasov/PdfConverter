package converter.adapters.pdfbox;

import converter.domain.text.TextFragment;
import converter.domain.text.TextStyle;
import org.apache.pdfbox.contentstream.operator.Operator;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDFontDescriptor;
import org.apache.pdfbox.pdmodel.graphics.color.PDColor;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Извлекает фрагменты текста страницы вместе с их габаритами и поворотом.
 * Координаты переводятся в систему страницы с осью Y вниз — ту же, что у линий
 * таблиц (см. {@link PdfBoxLineSegmentExtractor}).
 */
public final class PdfBoxTextFragmentExtractor {

    private final PDDocument document;

    public PdfBoxTextFragmentExtractor(PDDocument document) {
        this.document = document;
    }

    /** Фрагменты текста страницы (нумерация с нуля). */
    public List<TextFragment> extract(int pageIndex) throws IOException {
        if (pageIndex < 0 || pageIndex >= document.getNumberOfPages()) {
            return List.of();
        }
        return convert(readPositions(pageIndex));
    }

    private List<ColoredPosition> readPositions(int pageIndex) throws IOException {
        PositionCollector stripper = new PositionCollector();
        stripper.setSortByPosition(true);
        stripper.setStartPage(pageIndex + 1);
        stripper.setEndPage(pageIndex + 1);
        try {
            stripper.getText(document);
        } catch (IOException | RuntimeException exception) {
            // Битые встроенные шрифты не должны ронять конвертацию:
            // используем то, что успели собрать до ошибки.
        }
        return stripper.positions();
    }

    private static List<TextFragment> convert(List<ColoredPosition> positions) {
        List<TextFragment> fragments = new ArrayList<>();
        for (ColoredPosition entry : positions) {
            TextPosition position = entry.position();
            String text = position.getUnicode();
            if (text == null || text.isBlank()) {
                continue;
            }
            int orientation = Math.round(position.getDir());
            float x = position.getX();
            float y = position.getY();
            // Эффективный размер глифа: getFontSizeInPt() — это исходный Tf, без
            // масштаба матрицы текста, а getHeight() у части шрифтов нулевой.
            float height = orientation == 90 || orientation == 270
                    ? Math.abs(position.getXScale())
                    : Math.abs(position.getYScale());
            if (height <= 0) {
                height = position.getHeight();
            }
            if (height <= 0) {
                height = position.getFontSizeInPt();
            }
            float run = position.getWidthDirAdj();
            if (run <= 0) {
                run = position.getWidth();
            }
            if (run <= 0) {
                run = position.getWidthOfSpace();
            }
            if (run <= 0 || height <= 0) {
                continue;
            }
            fragments.add(box(text, orientation, x, y, run, height,
                    style(position, height, entry.rgb())));
        }
        return fragments;
    }

    /** Начертание фрагмента: гарнитура, размер, жирность, курсив и цвет. */
    private static TextStyle style(TextPosition position, float size, int rgb) {
        String name = position.getFont().getName();
        PDFontDescriptor descriptor = position.getFont().getFontDescriptor();
        String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
        boolean bold = (descriptor != null && descriptor.getFontWeight() >= 600)
                || lower.contains("bold");
        boolean italic = (descriptor != null && descriptor.isItalic())
                || lower.contains("italic") || lower.contains("oblique");
        return new TextStyle(FontNames.clean(name), size, bold, italic,
                String.format("%06X", rgb & 0xFFFFFF));
    }

    /**
     * Строит габарит фрагмента в координатах страницы (Y вниз) для заданного
     * направления текста: {@code x}/{@code y} — начало строки (базовая точка
     * первой буквы), {@code run} — длина по направлению текста.
     */
    private static TextFragment box(String text, int orientation, float x, float y,
                                    float run, float height, TextStyle style) {
        return switch (orientation) {
            case 90 -> new TextFragment(text, orientation, x - height, y - run, x, y, style);
            case 180 -> new TextFragment(text, orientation, x - run, y, x, y + height, style);
            case 270 -> new TextFragment(text, orientation, x, y, x + height, y + run, style);
            default -> new TextFragment(text, orientation, x, y - height, x + run, y, style);
        };
    }

    /** Позиция текста вместе с цветом заливки в момент отрисовки. */
    private record ColoredPosition(TextPosition position, int rgb) {
    }

    /** Собирает TextPosition страницы вместе с цветом текста. */
    private static final class PositionCollector extends PDFTextStripper {

        private final List<ColoredPosition> collected = new ArrayList<>();

        PositionCollector() {
            ColorOperators.register(this);
        }

        @Override
        protected void processTextPosition(TextPosition text) {
            PDColor color = getGraphicsState().getNonStrokingColor();
            int rgb = 0xFF000000;
            if (color != null) {
                try {
                    rgb = color.toRGB();
                } catch (IOException exception) {
                    rgb = 0xFF000000;
                }
            }
            collected.add(new ColoredPosition(text, rgb));
            super.processTextPosition(text);
        }

        @Override
        protected void processOperator(Operator operator, List<COSBase> operands) throws IOException {
            try {
                super.processOperator(operator, operands);
            } catch (IOException | RuntimeException exception) {
                // Битые встроенные шрифты/глифы: пропускаем только этот оператор,
                // чтобы не терять остальной текст страницы.
            }
        }

        List<ColoredPosition> positions() {
            return collected;
        }
    }
}

package converter.pdf;

import org.apache.pdfbox.contentstream.PDFStreamEngine;
import org.apache.pdfbox.contentstream.operator.Operator;
import org.apache.pdfbox.contentstream.operator.state.Concatenate;
import org.apache.pdfbox.contentstream.operator.state.Restore;
import org.apache.pdfbox.contentstream.operator.state.Save;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSNumber;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.util.Matrix;

import java.awt.geom.Point2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Извлекает вертикальные и горизонтальные линейные сегменты из контент-стрима
 * страницы PDF. Координаты переводятся в систему страницы с осью Y вниз и
 * близкие сегменты склеиваются.
 */
public final class LineSegmentExtractor {

    private static final float AXIS_TOLERANCE = 10.0f;
    private static final float MERGE_TOLERANCE = 5.0f;

    public PageSegments extractSegments(PDPage page) throws IOException {
        float pageHeight = page.getMediaBox().getHeight();
        SegmentEngine engine = new SegmentEngine(pageHeight);
        engine.processPage(page);
        return engine.buildResult();
    }

    private static final class SegmentEngine extends PDFStreamEngine {

        private final float pageHeight;

        private float subpathStartX;
        private float subpathStartY;
        private float currentX;
        private float currentY;
        private boolean hasCurrentPoint;

        private final List<float[]> rawVerticals = new ArrayList<>();
        private final List<float[]> rawHorizontals = new ArrayList<>();

        SegmentEngine(float pageHeight) {
            this.pageHeight = pageHeight;
            addOperator(new Concatenate(this));
            addOperator(new Save(this));
            addOperator(new Restore(this));
        }

        @Override
        protected void processOperator(Operator operator, List<COSBase> operands) throws IOException {
            switch (operator.getName()) {
                case "m" -> handleMoveTo(operands);
                case "l" -> handleLineTo(operands);
                case "re" -> handleRectangle(operands);
                case "h" -> handleClosePath();
                case "n", "S", "s", "f", "F", "f*", "B", "B*", "b", "b*" -> hasCurrentPoint = false;
                default -> super.processOperator(operator, operands);
            }
        }

        private void handleMoveTo(List<COSBase> operands) {
            if (operands.size() < 2) {
                return;
            }
            float[] point = transform(number(operands, 0), number(operands, 1));
            subpathStartX = point[0];
            subpathStartY = point[1];
            currentX = point[0];
            currentY = point[1];
            hasCurrentPoint = true;
        }

        private void handleLineTo(List<COSBase> operands) {
            if (!hasCurrentPoint || operands.size() < 2) {
                return;
            }
            float[] point = transform(number(operands, 0), number(operands, 1));
            addSegment(currentX, currentY, point[0], point[1]);
            currentX = point[0];
            currentY = point[1];
        }

        private void handleRectangle(List<COSBase> operands) {
            if (operands.size() < 4) {
                return;
            }
            float x = number(operands, 0);
            float y = number(operands, 1);
            float width = number(operands, 2);
            float height = number(operands, 3);

            float[] p0 = transform(x, y);
            float[] p1 = transform(x + width, y);
            float[] p2 = transform(x + width, y + height);
            float[] p3 = transform(x, y + height);

            addSegment(p0[0], p0[1], p1[0], p1[1]);
            addSegment(p1[0], p1[1], p2[0], p2[1]);
            addSegment(p2[0], p2[1], p3[0], p3[1]);
            addSegment(p3[0], p3[1], p0[0], p0[1]);

            subpathStartX = p0[0];
            subpathStartY = p0[1];
            currentX = p0[0];
            currentY = p0[1];
            hasCurrentPoint = true;
        }

        private void handleClosePath() {
            if (!hasCurrentPoint) {
                return;
            }
            addSegment(currentX, currentY, subpathStartX, subpathStartY);
            currentX = subpathStartX;
            currentY = subpathStartY;
        }

        private void addSegment(float x0, float y0, float x1, float y1) {
            float dx = Math.abs(x1 - x0);
            float dy = Math.abs(y1 - y0);
            if (dx <= AXIS_TOLERANCE && dy > AXIS_TOLERANCE) {
                float x = (x0 + x1) / 2.0f;
                rawVerticals.add(new float[]{x, Math.min(y0, y1), Math.max(y0, y1)});
            } else if (dy <= AXIS_TOLERANCE && dx > AXIS_TOLERANCE) {
                float y = (y0 + y1) / 2.0f;
                rawHorizontals.add(new float[]{y, Math.min(x0, x1), Math.max(x0, x1)});
            }
        }

        private static float number(List<COSBase> operands, int index) {
            return ((COSNumber) operands.get(index)).floatValue();
        }

        private float[] transform(float x, float y) {
            Matrix matrix = getGraphicsState().getCurrentTransformationMatrix();
            Point2D point = new Point2D.Float(x, y);
            matrix.transform(point);
            return new float[]{(float) point.getX(), pageHeight - (float) point.getY()};
        }

        PageSegments buildResult() {
            return new PageSegments(mergeSegments(rawVerticals), mergeSegments(rawHorizontals));
        }

        /** Склеивает сегменты с близкой координатой, если они перекрываются по длине. */
        private static List<float[]> mergeSegments(List<float[]> raw) {
            raw.sort((a, b) -> Float.compare(a[0], b[0]));
            List<float[]> merged = new ArrayList<>();
            for (float[] segment : raw) {
                boolean absorbed = false;
                for (float[] existing : merged) {
                    if (Math.abs(existing[0] - segment[0]) <= MERGE_TOLERANCE) {
                        float maxStart = Math.max(existing[1], segment[1]);
                        float minEnd = Math.min(existing[2], segment[2]);
                        if (maxStart <= minEnd + MERGE_TOLERANCE) {
                            existing[0] = (existing[0] + segment[0]) / 2.0f;
                            existing[1] = Math.min(existing[1], segment[1]);
                            existing[2] = Math.max(existing[2], segment[2]);
                            absorbed = true;
                            break;
                        }
                    }
                }
                if (!absorbed) {
                    merged.add(new float[]{segment[0], segment[1], segment[2]});
                }
            }
            return merged;
        }
    }
}

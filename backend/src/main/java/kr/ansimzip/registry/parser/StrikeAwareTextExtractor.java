package kr.ansimzip.registry.parser;

import java.awt.geom.Point2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.apache.pdfbox.contentstream.PDFGraphicsStreamEngine;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImage;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/**
 * 페이지별로 줄을 뽑으면서 글자마다 취소선(말소 표시) 여부를 붙인다.
 *
 * <p>등기부의 말소 표시는 글자 위에 그은 가로선이다. 글자층에는 표시가 없어서, 페이지에 그려진 가는 가로선을 모아 글자 높이의 가운데를 지나가는지로 판단한다. 표 테두리는
 * 글자 위·아래 칸 경계에 있으므로 걸리지 않는다.
 */
final class StrikeAwareTextExtractor extends PDFTextStripper {

    /** 글자 기준선에서 위로 이 비율(글자 크기 대비) 사이를 지나는 가로선만 취소선으로 본다. */
    private static final float BAND_TOP = 0.75f;

    private static final float BAND_BOTTOM = 0.05f;

    private static final float WATERMARK_MIN_SIZE = 30f;

    private final List<List<PdfLine>> pages = new ArrayList<>();

    /** 이보다 긴 가로선(취소선으로 쓰인 선 제외)을 표의 행 경계로 본다. */
    private static final float ROW_BORDER_MIN_LENGTH = 40f;

    private List<Pending> currentPage;
    private List<Segment> strikes = List.of();
    private final Set<Segment> hit = new HashSet<>();
    private final StringBuilder raw = new StringBuilder();
    private final List<Boolean> flags = new ArrayList<>();
    private float lineBaseline;

    private StrikeAwareTextExtractor() {
        setSortByPosition(true);
    }

    static List<List<PdfLine>> extract(PDDocument document) throws IOException {
        StrikeAwareTextExtractor extractor = new StrikeAwareTextExtractor();
        extractor.getText(document);
        return extractor.pages;
    }

    @Override
    protected void startPage(PDPage page) throws IOException {
        currentPage = new ArrayList<>();
        PDRectangle crop = page.getCropBox();
        LineCollector collector = new LineCollector(page);
        collector.processPage(page);
        List<Segment> collected = new ArrayList<>();
        for (Segment s : collector.segments) {
            collected.add(s.toTopLeft(crop));
        }
        // 뷰어에서 그은 취소선 주석도 같은 뜻으로 본다
        for (PDAnnotation annotation : page.getAnnotations()) {
            if ("StrikeOut".equals(annotation.getSubtype())) {
                PDRectangle r = annotation.getRectangle();
                float y = (r.getLowerLeftY() + r.getUpperRightY()) / 2;
                collected.add(
                        new Segment(r.getLowerLeftX(), r.getUpperRightX(), y).toTopLeft(crop));
            }
        }
        strikes = collected;
        hit.clear();
        super.startPage(page);
    }

    @Override
    protected void endPage(PDPage page) throws IOException {
        flushLine();
        // 취소선으로 쓰인 선을 뺀 나머지 긴 가로선 = 표의 행 경계
        List<Float> borders = new ArrayList<>();
        for (Segment s : strikes) {
            if (!hit.contains(s) && s.x2 - s.x1 >= ROW_BORDER_MIN_LENGTH) {
                borders.add(s.y);
            }
        }
        List<PdfLine> lines = new ArrayList<>();
        for (Pending p : currentPage) {
            int row = 0;
            for (float y : borders) {
                if (y < p.baseline) {
                    row++;
                }
            }
            lines.add(new PdfLine(p.raw, p.struck, p.baseline, row));
        }
        pages.add(lines);
        super.endPage(page);
    }

    /**
     * 열람용 PDF 의 "열 람 용" 워터마크 글자는 본문 줄 사이에 끼어들어 "제7열1453호"처럼 값을 깨뜨린다. 본문(10pt 안팎)보다 훨씬 큰 글자라 크기로 걸러
     * 낸다.
     */
    @Override
    protected void processTextPosition(TextPosition text) {
        if (Math.max(text.getYScale(), text.getHeightDir()) > WATERMARK_MIN_SIZE) {
            return;
        }
        super.processTextPosition(text);
    }

    @Override
    protected void writeString(String text, List<TextPosition> textPositions) {
        for (TextPosition tp : textPositions) {
            String unicode = tp.getUnicode();
            if (unicode == null) {
                continue;
            }
            if (raw.isEmpty()) {
                lineBaseline = tp.getYDirAdj();
            }
            boolean struck = isStruck(tp);
            for (int i = 0; i < unicode.length(); i++) {
                raw.append(unicode.charAt(i));
                flags.add(struck);
            }
        }
    }

    @Override
    protected void writeWordSeparator() {
        raw.append(' ');
        flags.add(false);
    }

    @Override
    protected void writeLineSeparator() {
        flushLine();
    }

    private void flushLine() {
        if (raw.isEmpty()) {
            return;
        }
        boolean[] struck = new boolean[flags.size()];
        for (int i = 0; i < struck.length; i++) {
            struck[i] = flags.get(i);
        }
        currentPage.add(new Pending(raw.toString(), struck, lineBaseline));
        raw.setLength(0);
        flags.clear();
    }

    private boolean isStruck(TextPosition tp) {
        float size = Math.max(tp.getYScale(), tp.getHeightDir());
        float baseline = tp.getYDirAdj();
        float top = baseline - BAND_TOP * size;
        float bottom = baseline - BAND_BOTTOM * size;
        float centerX = tp.getXDirAdj() + tp.getWidthDirAdj() / 2;
        for (Segment s : strikes) {
            if (s.y >= top && s.y <= bottom && s.x1 <= centerX && centerX <= s.x2) {
                hit.add(s);
                return true;
            }
        }
        return false;
    }

    /** 페이지가 끝나야 행 경계를 알 수 있어서 그때까지 들고 있는 줄. */
    private record Pending(String raw, boolean[] struck, float baseline) {}

    /** 가로선. x1 ≤ x2. */
    private record Segment(float x1, float x2, float y) {

        /** PDF 좌표(왼쪽 아래 원점) → 글자 위치와 같은 좌표(잘림 상자 왼쪽 위 원점). */
        Segment toTopLeft(PDRectangle crop) {
            return new Segment(
                    x1 - crop.getLowerLeftX(),
                    x2 - crop.getLowerLeftX(),
                    crop.getUpperRightY() - y);
        }
    }

    /** 페이지에 그려진 가는 가로선(선 긋기 또는 납작한 사각형 채우기)을 모은다. */
    private static final class LineCollector extends PDFGraphicsStreamEngine {

        private static final float MAX_THICKNESS = 2f;
        private static final float MIN_LENGTH = 2f;

        final List<Segment> segments = new ArrayList<>();
        private final List<float[]> lines = new ArrayList<>(); // x1, y1, x2, y2
        private final List<float[]> rects = new ArrayList<>(); // minX, minY, maxX, maxY
        private Point2D.Float current = new Point2D.Float();
        private Point2D.Float subpathStart = new Point2D.Float();

        LineCollector(PDPage page) {
            super(page);
        }

        @Override
        public void appendRectangle(Point2D p0, Point2D p1, Point2D p2, Point2D p3) {
            float minX =
                    (float)
                            Math.min(
                                    Math.min(p0.getX(), p1.getX()), Math.min(p2.getX(), p3.getX()));
            float maxX =
                    (float)
                            Math.max(
                                    Math.max(p0.getX(), p1.getX()), Math.max(p2.getX(), p3.getX()));
            float minY =
                    (float)
                            Math.min(
                                    Math.min(p0.getY(), p1.getY()), Math.min(p2.getY(), p3.getY()));
            float maxY =
                    (float)
                            Math.max(
                                    Math.max(p0.getY(), p1.getY()), Math.max(p2.getY(), p3.getY()));
            rects.add(new float[] {minX, minY, maxX, maxY});
            current = new Point2D.Float((float) p0.getX(), (float) p0.getY());
            subpathStart = current;
        }

        @Override
        public void moveTo(float x, float y) {
            current = new Point2D.Float(x, y);
            subpathStart = current;
        }

        @Override
        public void lineTo(float x, float y) {
            lines.add(new float[] {current.x, current.y, x, y});
            current = new Point2D.Float(x, y);
        }

        @Override
        public void curveTo(float x1, float y1, float x2, float y2, float x3, float y3) {
            current = new Point2D.Float(x3, y3);
        }

        @Override
        public Point2D getCurrentPoint() {
            return current;
        }

        @Override
        public void closePath() {
            lineTo(subpathStart.x, subpathStart.y);
        }

        @Override
        public void endPath() {
            clear();
        }

        @Override
        public void strokePath() {
            for (float[] l : lines) {
                if (Math.abs(l[1] - l[3]) < 1f && Math.abs(l[2] - l[0]) > MIN_LENGTH) {
                    segments.add(
                            new Segment(
                                    Math.min(l[0], l[2]), Math.max(l[0], l[2]), (l[1] + l[3]) / 2));
                }
            }
            addThinRects();
            clear();
        }

        @Override
        public void fillPath(int windingRule) {
            addThinRects();
            // lineTo 로 그린 납작한 다각형 채우기
            if (!lines.isEmpty()) {
                float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE;
                float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
                for (float[] l : lines) {
                    minX = Math.min(minX, Math.min(l[0], l[2]));
                    maxX = Math.max(maxX, Math.max(l[0], l[2]));
                    minY = Math.min(minY, Math.min(l[1], l[3]));
                    maxY = Math.max(maxY, Math.max(l[1], l[3]));
                }
                if (maxY - minY <= MAX_THICKNESS && maxX - minX > MIN_LENGTH) {
                    segments.add(new Segment(minX, maxX, (minY + maxY) / 2));
                }
            }
            clear();
        }

        @Override
        public void fillAndStrokePath(int windingRule) {
            List<float[]> savedLines = new ArrayList<>(lines);
            List<float[]> savedRects = new ArrayList<>(rects);
            fillPath(windingRule);
            lines.addAll(savedLines);
            rects.addAll(savedRects);
            strokePath();
        }

        private void addThinRects() {
            for (float[] r : rects) {
                if (r[3] - r[1] <= MAX_THICKNESS && r[2] - r[0] > MIN_LENGTH) {
                    segments.add(new Segment(r[0], r[2], (r[1] + r[3]) / 2));
                }
            }
        }

        private void clear() {
            lines.clear();
            rects.clear();
        }

        @Override
        public void clip(int windingRule) {}

        @Override
        public void drawImage(PDImage pdImage) {}

        @Override
        public void shadingFill(COSName shadingName) {}
    }
}

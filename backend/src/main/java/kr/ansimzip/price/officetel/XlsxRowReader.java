package kr.ansimzip.price.officetel;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * xlsx 를 한 줄씩 읽는다. 국세청 파일은 압축을 풀면 1.5GB(시트 5개)라 한 번에 메모리에 올리지 않고 StAX 로 흘려 읽는다. 새 라이브러리를 들이지 않으려고
 * 필요한 만큼(공유 문자열 · 숫자 · 인라인 문자열)만 직접 읽는다.
 */
public final class XlsxRowReader {

    private static final Pattern SHEET = Pattern.compile("xl/worksheets/sheet(\\d+)\\.xml");
    private static final Pattern CELL_REF = Pattern.compile("([A-Z]+)\\d+");

    private XlsxRowReader() {}

    /** 모든 시트의 모든 줄을 시트 번호 순서로 넘긴다. 빈 칸은 "" 이고, 줄 길이는 그 줄의 마지막 칸까지 */
    public static void read(Path file, Consumer<String[]> rows) {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            List<String> shared = sharedStrings(zip);
            List<ZipEntry> sheets = new ArrayList<>();
            zip.stream().filter(e -> SHEET.matcher(e.getName()).matches()).forEach(sheets::add);
            sheets.sort(Comparator.comparingInt(XlsxRowReader::sheetNo));
            for (ZipEntry sheet : sheets) {
                try (InputStream in = zip.getInputStream(sheet)) {
                    readSheet(in, shared, rows);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (XMLStreamException e) {
            throw new IllegalStateException("xlsx 를 읽지 못했어요: " + e.getMessage(), e);
        }
    }

    private static int sheetNo(ZipEntry e) {
        Matcher m = SHEET.matcher(e.getName());
        return m.matches() ? Integer.parseInt(m.group(1)) : Integer.MAX_VALUE;
    }

    private static XMLInputFactory factory() {
        XMLInputFactory f = XMLInputFactory.newFactory();
        // 외부 엔티티를 읽지 않는다 (받은 파일을 그대로 열기 때문)
        f.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        f.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        return f;
    }

    private static List<String> sharedStrings(ZipFile zip) throws IOException, XMLStreamException {
        List<String> out = new ArrayList<>();
        ZipEntry entry = zip.getEntry("xl/sharedStrings.xml");
        if (entry == null) return out;
        try (InputStream in = zip.getInputStream(entry)) {
            XMLStreamReader r = factory().createXMLStreamReader(in);
            StringBuilder text = null;
            boolean inT = false;
            while (r.hasNext()) {
                int ev = r.next();
                if (ev == XMLStreamConstants.START_ELEMENT) {
                    switch (r.getLocalName()) {
                        case "si" -> text = new StringBuilder();
                        case "t" -> inT = true;
                        // 윗주(rPh)의 글자는 셀 값이 아니다
                        case "rPh" -> skip(r);
                        default -> {}
                    }
                } else if (ev == XMLStreamConstants.CHARACTERS && inT && text != null) {
                    text.append(r.getText());
                } else if (ev == XMLStreamConstants.END_ELEMENT) {
                    if (r.getLocalName().equals("t")) inT = false;
                    else if (r.getLocalName().equals("si") && text != null) {
                        out.add(text.toString());
                        text = null;
                    }
                }
            }
            r.close();
        }
        return out;
    }

    private static void skip(XMLStreamReader r) throws XMLStreamException {
        int depth = 1;
        while (depth > 0 && r.hasNext()) {
            int ev = r.next();
            if (ev == XMLStreamConstants.START_ELEMENT) depth++;
            else if (ev == XMLStreamConstants.END_ELEMENT) depth--;
        }
    }

    private static void readSheet(InputStream in, List<String> shared, Consumer<String[]> rows)
            throws XMLStreamException {
        XMLStreamReader r = factory().createXMLStreamReader(in);
        String[] row = null;
        int col = -1;
        String type = null;
        StringBuilder value = new StringBuilder();
        boolean inValue = false;
        while (r.hasNext()) {
            int ev = r.next();
            if (ev == XMLStreamConstants.START_ELEMENT) {
                switch (r.getLocalName()) {
                    case "row" -> row = new String[0];
                    case "c" -> {
                        col = column(r.getAttributeValue(null, "r"), col + 1);
                        type = r.getAttributeValue(null, "t");
                        value.setLength(0);
                    }
                    case "v", "t" -> inValue = true;
                    default -> {}
                }
            } else if (ev == XMLStreamConstants.CHARACTERS && inValue) {
                value.append(r.getText());
            } else if (ev == XMLStreamConstants.END_ELEMENT) {
                switch (r.getLocalName()) {
                    case "v", "t" -> inValue = false;
                    case "c" -> {
                        if (row != null && col >= 0) {
                            if (row.length <= col) {
                                int old = row.length;
                                row = Arrays.copyOf(row, col + 1);
                                Arrays.fill(row, old, col + 1, "");
                            }
                            row[col] = cell(type, value.toString(), shared);
                        }
                    }
                    case "row" -> {
                        if (row != null) rows.accept(row);
                        row = null;
                        col = -1;
                    }
                    default -> {}
                }
            }
        }
        r.close();
    }

    private static String cell(String type, String raw, List<String> shared) {
        if ("s".equals(type)) {
            int i = Integer.parseInt(raw.trim());
            return i >= 0 && i < shared.size() ? shared.get(i) : "";
        }
        return raw;
    }

    /** "M12" → 12 (0부터). 칸 주소가 없으면 앞 칸 다음 */
    static int column(String ref, int fallback) {
        if (ref == null) return fallback;
        Matcher m = CELL_REF.matcher(ref);
        if (!m.matches()) return fallback;
        int n = 0;
        for (char c : m.group(1).toCharArray()) n = n * 26 + (c - 'A' + 1);
        return n - 1;
    }
}

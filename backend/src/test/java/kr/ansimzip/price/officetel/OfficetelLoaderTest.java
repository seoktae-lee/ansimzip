package kr.ansimzip.price.officetel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import kr.ansimzip.price.domain.OfficialPriceStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 국세청 파일과 같은 모양의 작은 xlsx 를 만들어 실제 DB 에 넣고 조회까지 해 본다. 고시일은 실제 데이터와 겹치지 않게 2099-01-01 을 쓰고 끝나면 지운다.
 */
@SpringBootTest
class OfficetelLoaderTest {

    private static final String[] HEADER = {
        "상가건물번호",
        "상가종류코드",
        "고시일자",
        "법정동코드",
        "특수지코드",
        "번지",
        "호",
        "상가건물블록주소",
        "상가건물동주소",
        "건물층구분코드",
        "상가건물층주소",
        "상가건물호주소",
        "고시가격",
        "전용면적",
        "공유면적"
    };
    private static final String DATE = "20990101";
    private static final String ADM = "9999010100";
    private static final String PNU = ADM + "107050001";

    @Autowired OfficetelLoader loader;
    @Autowired OfficetelLookup lookup;
    @Autowired JdbcTemplate jdbc;
    @TempDir Path dir;

    @AfterEach
    void cleanup() {
        jdbc.update("delete from officetel_building where notice_date = '2099-01-01'");
    }

    @Test
    void 오피스텔만_넣고_중복_행은_지우고_시트_경계의_건물은_합친다() throws IOException {
        List<String[]> sheet1 = new ArrayList<>();
        sheet1.add(HEADER);
        sheet1.add(row("1", "오피스텔", ADM, "1(단일)", "지상층", "4", "401", "3096000", "50.3", "51.49"));
        sheet1.add(row("1", "오피스텔", ADM, "1(단일)", "지상층", "4", "401", "3096000", "50.3", "51.49"));
        sheet1.add(
                row(
                        "1",
                        "오피스텔",
                        ADM,
                        "1(단일)",
                        "지상층",
                        "8",
                        "13",
                        "1000000",
                        "19.111000000000001",
                        "5"));
        sheet1.add(row("1", "상가", ADM, "1(단일)", "지상층", "1", "101", "9000000", "10", "10"));
        sheet1.add(row("2", "오피스텔", "9999020200", "1(단일)", "지상층", "2", "201", "1000000", "10", ""));
        List<String[]> sheet2 = new ArrayList<>();
        sheet2.add(HEADER);
        sheet2.add(row("1", "오피스텔", ADM, "1(단일)", "지상층", "5", "501", "2000000", "10", "5"));
        Path file = xlsx(sheet1, sheet2);

        var result = loader.load(file, null);

        assertThat(result.buildings()).isEqualTo(2);
        assertThat(result.duplicates()).isEqualTo(1);
        assertThat(result.units()).isEqualTo(4);
        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from officetel_building where notice_date = '2099-01-01'",
                                Integer.class))
                .isEqualTo(2);
        // 부동소수 꼬리는 소수 셋째 자리로
        assertThat(
                        jdbc.queryForObject(
                                "select exclusive_area::text from officetel_unit u join officetel_building g"
                                        + " on g.id = u.building_id where g.notice_date = '2099-01-01'"
                                        + " and u.ho_raw = '13'",
                                String.class))
                .isEqualTo("19.111");

        var found = lookup.find(PNU, null, "401", null, null);
        assertThat(found.status()).isEqualTo(OfficialPriceStatus.FOUND);
        assertThat(found.price()).isEqualTo(315_141_840L);
        assertThat(found.baseYear()).isEqualTo(2099);
        // 시트 2에 이어진 같은 건물
        assertThat(lookup.find(PNU, null, "501", null, null).price()).isEqualTo(30_000_000L);
        // 호 칸에 층이 빠진 행
        assertThat(lookup.find(PNU, null, "813", null, null).price()).isEqualTo(24_111_000L);
    }

    @Test
    void 지역을_고르면_그_지역만_지우고_다시_넣는다() throws IOException {
        List<String[]> rows = new ArrayList<>();
        rows.add(HEADER);
        rows.add(row("1", "오피스텔", ADM, "1(단일)", "지상층", "4", "401", "1000000", "1", "1"));
        rows.add(row("2", "오피스텔", "9999020200", "1(단일)", "지상층", "2", "201", "1000000", "1", "1"));
        Path file = xlsx(rows);

        loader.load(file, null);
        var again = loader.load(file, "99990101");

        assertThat(again.buildings()).isEqualTo(1);
        assertThat(
                        jdbc.queryForObject(
                                "select count(*) from officetel_building where notice_date = '2099-01-01'",
                                Integer.class))
                .isEqualTo(2);
    }

    @Test
    void 머리글이_다르면_넣지_않는다() throws IOException {
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[] {"번호", "종류"});
        Path file = xlsx(rows);

        assertThatThrownBy(() -> loader.load(file, null)).hasMessageContaining("머리글");
    }

    private static String[] row(
            String no,
            String kind,
            String adm,
            String dong,
            String floorType,
            String floor,
            String ho,
            String price,
            String excl,
            String shared) {
        return new String[] {
            no, kind, DATE, adm, "일반지번", "0705", "0001", "테스트오피스텔", dong, floorType, floor, ho,
            price, excl, shared
        };
    }

    /** 숫자 칸(번호 · 가격 · 면적)은 실제 파일처럼 숫자로, 나머지는 공유 문자열로 쓴다. 빈 칸은 셀을 아예 쓰지 않는다 */
    @SafeVarargs
    private Path xlsx(List<String[]>... sheets) throws IOException {
        Map<String, Integer> shared = new LinkedHashMap<>();
        List<String> sheetXml = new ArrayList<>();
        for (List<String[]> rows : sheets) {
            StringBuilder sb =
                    new StringBuilder(
                            "<?xml version=\"1.0\" encoding=\"UTF-8\"?><worksheet"
                                    + " xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>");
            for (int r = 0; r < rows.size(); r++) {
                String[] row = rows.get(r);
                sb.append("<row r=\"").append(r + 1).append("\">");
                for (int c = 0; c < row.length; c++) {
                    String v = row[c];
                    if (v == null || v.isEmpty()) continue;
                    String ref = (char) ('A' + c) + Integer.toString(r + 1);
                    boolean number = r > 0 && (c == 0 || c >= 12);
                    if (number) {
                        sb.append("<c r=\"")
                                .append(ref)
                                .append("\"><v>")
                                .append(v)
                                .append("</v></c>");
                    } else {
                        int i = shared.computeIfAbsent(v, k -> shared.size());
                        sb.append("<c r=\"")
                                .append(ref)
                                .append("\" t=\"s\"><v>")
                                .append(i)
                                .append("</v></c>");
                    }
                }
                sb.append("</row>");
            }
            sb.append("</sheetData></worksheet>");
            sheetXml.add(sb.toString());
        }
        StringBuilder sst =
                new StringBuilder(
                        "<?xml version=\"1.0\" encoding=\"UTF-8\"?><sst"
                                + " xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
        shared.keySet().forEach(s -> sst.append("<si><t>").append(s).append("</t></si>"));
        sst.append("</sst>");

        Path file = dir.resolve("nts-" + System.nanoTime() + ".xlsx");
        try (OutputStream out = Files.newOutputStream(file);
                ZipOutputStream zip = new ZipOutputStream(out)) {
            put(zip, "xl/sharedStrings.xml", sst.toString());
            for (int i = 0; i < sheetXml.size(); i++) {
                put(zip, "xl/worksheets/sheet" + (i + 1) + ".xml", sheetXml.get(i));
            }
        }
        return file;
    }

    private static void put(ZipOutputStream zip, String name, String xml) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(xml.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}

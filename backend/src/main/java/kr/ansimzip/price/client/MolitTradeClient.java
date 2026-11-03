package kr.ansimzip.price.client;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import kr.ansimzip.price.domain.HouseType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * 국토부 실거래 실제 호출 (API.md 8-9). JSON 은 결과가 1건이면 item 이 배열이 아니라서 XML 로 받는다. 값이 없는 칸은 공백 한 칸으로 오므로 모두
 * trim 한다.
 */
public class MolitTradeClient implements TradeClient {

    static final String BASE_URL = "https://apis.data.go.kr/1613000/";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final int ROWS = 1000;

    private final RestClient restClient;
    private final String serviceKey;

    public MolitTradeClient(String serviceKey) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(TIMEOUT);
        this.restClient = RestClient.builder().baseUrl(BASE_URL).requestFactory(factory).build();
        this.serviceKey = serviceKey;
    }

    static String path(HouseType type) {
        return switch (type) {
            case VILLA -> "RTMSDataSvcRHTrade2/getRTMSDataSvcRHTrade2";
            case OFFICETEL -> "RTMSDataSvcOffiTrade/getRTMSDataSvcOffiTrade";
            case APARTMENT -> "RTMSDataSvcAptTradeDev/getRTMSDataSvcAptTradeDev";
        };
    }

    @Override
    public List<Trade> fetch(HouseType type, String lawdCd, YearMonth month) {
        String ym = "%04d%02d".formatted(month.getYear(), month.getMonthValue());
        List<Trade> out = new ArrayList<>();
        for (int page = 1; ; page++) {
            Document doc = call(type, lawdCd, ym, page);
            String code = text(doc.getDocumentElement(), "resultCode");
            if (!code.isEmpty() && !"000".equals(code) && !"00".equals(code)) {
                throw new TradeUnavailableException("실거래 resultCode " + code);
            }
            NodeList items = doc.getElementsByTagName("item");
            for (int i = 0; i < items.getLength(); i++) {
                Trade t = toTrade((Element) items.item(i));
                if (t != null) {
                    out.add(t);
                }
            }
            String total = text(doc.getDocumentElement(), "totalCount");
            int totalCount = total.isEmpty() ? 0 : Integer.parseInt(total);
            if (page * ROWS >= totalCount) {
                return out;
            }
        }
    }

    private Document call(HouseType type, String lawdCd, String ym, int page) {
        byte[] body;
        try {
            body =
                    restClient
                            .get()
                            .uri(
                                    uri ->
                                            uri.path(path(type))
                                                    .queryParam("serviceKey", "{key}")
                                                    .queryParam("LAWD_CD", "{lawd}")
                                                    .queryParam("DEAL_YMD", "{ym}")
                                                    .queryParam("pageNo", "{page}")
                                                    .queryParam("numOfRows", ROWS)
                                                    .build(serviceKey, lawdCd, ym, page))
                            .retrieve()
                            .body(byte[].class);
        } catch (RestClientResponseException e) {
            // 잘못된 키는 403 + XML 로 온다
            throw new TradeUnavailableException("실거래 HTTP " + e.getStatusCode().value());
        } catch (RuntimeException e) {
            throw new TradeUnavailableException("실거래 호출 실패: " + e.getClass().getSimpleName());
        }
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            return f.newDocumentBuilder().parse(new ByteArrayInputStream(body));
        } catch (Exception e) {
            throw new TradeUnavailableException("실거래 응답이 XML 이 아니다");
        }
    }

    static Trade toTrade(Element item) {
        String amount = text(item, "dealAmount").replace(",", "");
        String year = text(item, "dealYear");
        String month = text(item, "dealMonth");
        String day = text(item, "dealDay");
        if (amount.isEmpty() || year.isEmpty() || month.isEmpty() || day.isEmpty()) {
            return null;
        }
        // 금액 · 날짜를 못 읽는 줄은 건너뛴다(한 줄 때문에 12개월 전체가 실패하지 않게). 층 · 면적은 못 읽으면 비운다
        LocalDate date;
        long won;
        try {
            date =
                    LocalDate.of(
                            Integer.parseInt(year), Integer.parseInt(month), Integer.parseInt(day));
            won = Long.parseLong(amount) * 10_000L; // 만 원 → 원
        } catch (NumberFormatException | DateTimeException e) {
            return null;
        }
        return new Trade(
                date,
                parseInt(text(item, "floor")),
                won,
                parseDecimal(text(item, "excluUseAr")),
                text(item, "umdNm"),
                text(item, "jibun"),
                "O".equals(text(item, "cdealType")));
    }

    private static Integer parseInt(String value) {
        try {
            return value.isEmpty() ? null : Integer.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static BigDecimal parseDecimal(String value) {
        try {
            return value.isEmpty() ? null : new BigDecimal(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String text(Element parent, String tag) {
        NodeList list = parent.getElementsByTagName(tag);
        if (list.getLength() == 0) {
            return "";
        }
        Node n = list.item(0);
        return n.getTextContent() == null ? "" : n.getTextContent().trim();
    }
}

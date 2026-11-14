package kr.ansimzip.price.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * 2026년 법정동코드 변경 변환표 (API.md 4-2, {@code data/adm_code_map.csv}). 주소 검색은 새 코드를 주지만 브이월드에는 옛 코드로만 남은
 * 값이 있어서, 새 코드 → 옛 코드들을 찾아 함께 호출한다.
 */
@Component
public class AdmCodeMap {

    private final Map<String, List<String>> oldByNew;

    public AdmCodeMap() {
        this(load());
    }

    /** 시험용. 실제로는 data/adm_code_map.csv 를 읽는다 */
    public AdmCodeMap(Map<String, List<String>> oldByNew) {
        this.oldByNew = oldByNew;
    }

    /** 새 법정동코드(10자리)의 옛 코드들. 바뀐 적 없으면 빈 목록 */
    public List<String> oldCodes(String newAdmCd) {
        return oldByNew.getOrDefault(newAdmCd, List.of());
    }

    private static Map<String, List<String>> load() {
        Map<String, List<String>> map = new HashMap<>();
        var resource = new ClassPathResource("data/adm_code_map.csv");
        try (BufferedReader r =
                new BufferedReader(
                        new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            r.readLine(); // 머리글 old_adm_cd,new_adm_cd,new_name
            for (String line; (line = r.readLine()) != null; ) {
                String[] cols = line.split(",", 3);
                if (cols.length >= 2 && !cols[0].isBlank() && !cols[1].isBlank()) {
                    map.computeIfAbsent(cols[1].trim(), k -> new ArrayList<>()).add(cols[0].trim());
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        map.replaceAll((k, v) -> List.copyOf(v));
        return Map.copyOf(map);
    }
}

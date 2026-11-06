package kr.ansimzip.registry.parser;

/**
 * PDF 한 줄. 취소선(말소) 글자는 글자층에서 일반 글자와 똑같이 나오므로, 글자마다 취소선 여부를 같이 든다.
 *
 * @param raw 취소선 글자까지 포함한 원문
 * @param struck raw 의 글자 하나하나가 취소선 위에 있는지
 * @param baseline 첫 글자의 기준선(페이지 위에서부터, pt)
 * @param row 페이지 안에서 몇 번째 표 행인지(위쪽 행 경계선 개수). 같은 값이면 같은 행
 */
record PdfLine(String raw, boolean[] struck, float baseline, int row) {

    /** 취소선 글자를 뺀 글자. */
    String clean() {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            if (!struck[i]) {
                sb.append(raw.charAt(i));
            }
        }
        return sb.toString();
    }

    /** [from, to) 구간의 공백이 아닌 글자 중 취소선 비율. */
    double struckRatio(int from, int to) {
        int total = 0;
        int hit = 0;
        for (int i = Math.max(0, from); i < Math.min(to, raw.length()); i++) {
            if (Character.isWhitespace(raw.charAt(i))) {
                continue;
            }
            total++;
            if (struck[i]) {
                hit++;
            }
        }
        return total == 0 ? 0 : (double) hit / total;
    }
}

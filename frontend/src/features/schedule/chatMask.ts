/** 브라우저 미리 가리기. 자유 문장 속 모든 실명을 탐지하는 개인정보 판별기는 아니다. */
export function maskChatForReview(text: string) {
  let count = 0;
  const masked = text
    .replace(/(^|\n)([ \t]*)\[[^\]\n]+\]/g, (_match, line, space) => {
      if (/\[\s*(?:\d|(?:AM|PM|\uC624\uC804|\uC624\uD6C4)\s*\d)/i.test(_match)) return _match;
      count++;
      return `${line}${space}[참여자]`;
    })
    .replace(
      /(?<!\d)(?:\+82[-. ]?(?:0)?1[016789]|01[016789])[-. ]?\d{3,4}[-. ]?\d{4}(?!\d)/g,
      () => {
        count++;
        return "[전화번호]";
      },
    );
  return { text: masked, count };
}

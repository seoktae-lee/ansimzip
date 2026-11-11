import { createCn } from "cn/config";

// index.css의 --text-* 토큰을 색상으로 해석하면 text-fg와 합칠 때 크기가 사라진다.
export const cn = createCn({
  extend: {
    classGroups: {
      "font-size": [
        { text: ["dday", "hero", "title", "figure", "heading", "body", "label", "caption"] },
      ],
    },
  },
});

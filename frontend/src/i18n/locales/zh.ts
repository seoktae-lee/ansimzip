// 번역 전. 빈 키는 한국어(ko)로 대신 보인다(i18n/index.ts 의 fallbackLng).
// 번역할 때는 ko.ts 와 같은 키 구조로 채운다.
import type { Resource } from "@/i18n";

const zh: Resource = {
  notifications: {
    open: "通知设置",
    header: "通知",
    title: "将在待办事项日期提醒您",
    onTitle: "已开启通知",
    desc: "在此设备上接收合同待办事项通知。",
    when: "将在待办日前一天晚上8点和当天早晨8点提醒。迁入申报还会一并提醒效力自申报次日0时起生效。",
    privacy: "通知中仅显示待办事项名称与数量，不会发送姓名、地址、金额。",
    loading: "正在检查通知状态",
    login: "登录并开启通知",
    enable: "开启通知",
    disable: "关闭此设备通知",
    retry: "重新加载",
    toTimeline: "前往时间线",
    note: "点击后设备将询问是否允许通知",
    disabledInMe: "已在我的信息中关闭通知，当前不会发送。可在我的信息中重新开启。",
    homeTitle: "iPhone需添加到主屏幕才能接收通知",
    homeStep1: "点击Safari的分享按钮（方块带向上箭头）",
    homeStep2: "点击“添加到主屏幕”",
    homeStep3: "从主屏幕打开安心Zip，再次登录后点击“开启通知”",
    homeLoginNote: "主屏幕应用与Safari登录相互独立，需在应用内重新登录。",
    iosTooOld: "iOS 16.4及以上版本方可接收通知。时间线D-Day倒计时仍可正常查看。",
    unsupported: "此浏览器不支持通知。时间线D-Day倒计时仍可正常查看。",
    denied: "通知已被拒绝。请在设备设置中允许此应用（或浏览器）的通知后重新打开。",
    noKey: "当前服务器暂无法发送通知。时间线D-Day倒计时仍可正常查看。",
    error: "无法加载通知设置，请重新加载。",
    failed: "无法更改通知设置，请重试。",
  },
};

export default zh;

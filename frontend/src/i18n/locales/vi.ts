// 번역 전. 빈 키는 한국어(ko)로 대신 보인다(i18n/index.ts 의 fallbackLng).
// 번역할 때는 ko.ts 와 같은 키 구조로 채운다.
import type { Resource } from "@/i18n";

const vi: Resource = {
  notifications: {
    open: "Cài đặt thông báo",
    header: "Thông báo",
    title: "Chúng tôi sẽ nhắc bạn vào ngày làm việc",
    onTitle: "Đang nhận thông báo",
    desc: "Nhận thông báo việc cần làm trong hợp đồng trên thiết bị này.",
    when: "Nhắc nhở lúc 8 giờ tối hôm trước và 8 giờ sáng ngày làm việc. Khai báo chuyển đến cũng nhắc hiệu lực bắt đầu từ 0 giờ ngày hôm sau.",
    privacy: "Thông báo chỉ hiện tên và số lượng việc cần làm. Không gửi tên, địa chỉ, số tiền.",
    loading: "Đang kiểm tra trạng thái thông báo",
    login: "Đăng nhập và bật thông báo",
    enable: "Bật thông báo",
    disable: "Tắt thông báo trên thiết bị này",
    retry: "Tải lại",
    toTimeline: "Về dòng thời gian",
    note: "Nhấn vào, thiết bị sẽ hỏi có cho phép thông báo không",
    disabledInMe:
      "Thông báo đang tắt trong Thông tin của tôi nên hiện không gửi. Bạn có thể bật lại trong Thông tin của tôi.",
    homeTitle: "iPhone cần thêm vào Màn hình chính để nhận thông báo",
    homeStep1: "Nhấn nút Chia sẻ trong Safari (hình vuông có mũi tên hướng lên)",
    homeStep2: "Nhấn ‘Thêm vào Màn hình chính’",
    homeStep3: "Mở AnsimZip từ Màn hình chính, đăng nhập lại một lần nữa rồi nhấn ‘Bật thông báo’",
    homeLoginNote:
      "Ứng dụng Màn hình chính đăng nhập riêng với Safari nên cần đăng nhập lại bên trong ứng dụng.",
    iosTooOld:
      "Có thể nhận thông báo từ iOS 16.4 trở lên. Vẫn có thể xem D-Day trên dòng thời gian bình thường.",
    unsupported:
      "Trình duyệt này không hỗ trợ thông báo. Vẫn có thể xem D-Day trên dòng thời gian bình thường.",
    denied:
      "Thông báo đang bị chặn. Vui lòng cho phép thông báo cho ứng dụng (hoặc trình duyệt) trong cài đặt thiết bị rồi mở lại.",
    noKey:
      "Máy chủ này hiện chưa thể gửi thông báo. Vẫn có thể xem D-Day trên dòng thời gian bình thường.",
    error: "Không tải được cài đặt thông báo. Vui lòng tải lại.",
    failed: "Không đổi được cài đặt thông báo. Vui lòng thử lại.",
  },
};

export default vi;

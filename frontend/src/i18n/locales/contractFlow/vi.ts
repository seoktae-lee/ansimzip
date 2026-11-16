// 계약 전 · 계약 후 · 내 정보 · 온보딩 · 쉬운 말 화면 베트남어 문구. 설명은 contractFlow/en.ts 맨 위 참고.
import type { Resource } from "@/i18n";

const vi = {
  onboarding: {
    title: "Xin chào,\nchào mừng bạn",
    nativeTitle: "Hợp đồng thuê đầu tiên,\nbạn không đơn độc",
    nativeIntro: "Từng bước kiểm tra từ trước khi ký hợp đồng đến khi chuyển vào ở.",
    features: "AnsimZip giúp bạn kiểm tra",
    before: "Trước khi ký",
    clauses: "Điều khoản mẫu",
    dates: "Ngày quan trọng",
    balance: "Trước khi trả hết tiền",
    who: "Chọn công dân Hàn Quốc hoặc người nước ngoài",
    korean: "Công dân Hàn Quốc",
    foreigner: "Người nước ngoài",
    language: "Chọn ngôn ngữ",
  },
  before: {
    toTimeline: "Về dòng thời gian",
    address: {
      label: "Địa chỉ nhà",
      placeholder: "Tìm theo địa chỉ tên đường hoặc số lô",
      change: "Đổi",
      empty: "Không có kết quả",
      dong: "Tòa (dong)",
      ho: "Phòng (ho)",
    },
    price: {
      title: "Xem tiền bảo đảm bằng bao nhiêu %\ngiá công bố chính thức",
      desc: "Đặt giá do nhà nước công bố cạnh tiền bảo đảm của bạn và chỉ tính tỷ lệ",
      houseTypeLabel: "Loại nhà",
      houseType: {
        VILLA: "Nhà nhiều hộ (villa)",
        APARTMENT: "Căn hộ chung cư",
        OFFICETEL: "Officetel",
      },
      officetelHint:
        "Với officetel, chúng tôi tính bằng giá tiêu chuẩn của Cục Thuế Quốc gia thay cho giá công bố",
      depositLabel: "Tiền bảo đảm (đơn vị 10.000 won)",
      depositPlaceholder: "Ví dụ: 20000",
      depositPreview: "{{amount}} won",
      areaLabel: "Diện tích sử dụng riêng (㎡, không bắt buộc)",
      areaPlaceholder: "Diện tích ghi trong hợp đồng",
      areaHint: "Nếu nhập, chỉ hiện các giao dịch có diện tích tương tự",
      search: "Tính tỷ lệ",
      searching: "Đang tải giá công bố và giá giao dịch thực tế",
      privacyNote: "Chúng tôi không lưu địa chỉ và tiền bảo đảm bạn nhập",
      ratioLabel: "Tiền bảo đảm ÷ {{priceName}}",
      deposit: "Tiền bảo đảm của tôi",
      baseYear: "{{priceName}} năm {{year}}",
      priceName: {
        PUBLIC_HOUSING_PRICE: "giá nhà chung cư công bố",
        NTS_STANDARD_PRICE: "giá tiêu chuẩn của Cục Thuế Quốc gia",
      },
      priceNote: {
        PUBLIC_HOUSING_PRICE:
          "Giá công bố do nhà nước định và công bố mỗi năm nên khác với giá thị trường. Hãy xem tỷ lệ và tự quyết định.",
        NTS_STANDARD_PRICE:
          "Giá tiêu chuẩn do Cục Thuế Quốc gia định vào ngày 1 tháng 1 hằng năm để tính thuế nên khác với giá thị trường. Hãy xem tỷ lệ và tự quyết định.",
      },
      notFoundTitle: {
        PUBLIC_HOUSING_PRICE: "Không tìm thấy giá công bố của căn nhà này",
        NTS_STANDARD_PRICE: "Không tìm thấy giá tiêu chuẩn của officetel này",
      },
      notFoundDesc: {
        PUBLIC_HOUSING_PRICE:
          "Có thể tòa · phòng được ghi khác với dữ liệu công bố, hoặc là tòa nhà mới chưa được công bố giá. Hãy kiểm tra lại tòa · phòng, hoặc tự tìm trên trang tra cứu giá công bố bất động sản (realtyprice.kr).",
        NTS_STANDARD_PRICE:
          "Có thể tòa · phòng được ghi khác với dữ liệu của Cục Thuế Quốc gia, hoặc tòa nhà được xây sau ngày 1 tháng 1 năm nay. Hãy kiểm tra lại tòa · phòng, hoặc tự tìm trên Hometax.",
      },
      unavailableTitle: {
        PUBLIC_HOUSING_PRICE: "Không tải được giá công bố",
        NTS_STANDARD_PRICE: "Không tải được giá tiêu chuẩn",
      },
      unavailableDesc: {
        PUBLIC_HOUSING_PRICE:
          "Máy chủ của cơ quan không phản hồi. Điều này không có nghĩa là không có giá công bố.",
        NTS_STANDARD_PRICE:
          "Chúng tôi vẫn đang chuẩn bị dữ liệu giá tiêu chuẩn. Điều này không có nghĩa là không có giá tiêu chuẩn.",
      },
      candidatesTitle: "Cùng một phòng có nhiều dòng",
      candidatesDesc:
        "Dữ liệu của Cục Thuế Quốc gia có nhiều dòng cho cùng một phòng với giá trị khác nhau. Hãy chọn dòng có tầng và diện tích khớp với hợp đồng.",
      candidateHo: "Phòng {{ho}}",
      candidateArea: "Riêng {{exclusive}}㎡ · chung {{shared}}㎡",
      hometaxStandardPrice: "Tự tìm giá tiêu chuẩn officetel",
      failedTitle: "Không tra cứu được",
      failedKept: "Địa chỉ và tiền bảo đảm bạn nhập vẫn còn trên màn hình này",
      tradesTitle: "Giao dịch mua bán trong cùng tòa nhà",
      tradesPeriod: "{{from}} ~ {{to}} · Giá giao dịch thực tế của Bộ Đất đai",
      tradesEmpty:
        "Không có giao dịch mua bán nào được khai báo trong tòa nhà này trong thời gian này",
      tradeFloor: "Tầng {{floor}}",
      tradeBasement: "Tầng hầm {{floor}}",
      tradeArea: "{{area}}㎡",
      tradesNote:
        "Đây là giá mua bán nhà, không phải tiền bảo đảm thuê nhà. Đã loại bỏ các giao dịch bị hủy.",
      done: "Xong",
      searchAnother: "Tra cứu nhà khác",
    },
    timeline: {
      heading: "Cần xem trước khi ký",
      first: "Làm việc này trước",
      preparing: "Đang chuẩn bị",
      laterTitle: "Sẽ hiện khi bạn nhập ngày ký và ngày trả số tiền còn lại",
      laterDesc:
        "D-Day trả số tiền còn lại · khai báo chuyển đến có hiệu lực (0 giờ ngày hôm sau) · xem lại hồ sơ đăng ký · khai báo thay đổi nơi ở của người nước ngoài",
    },
    registry: {
      title: "Tải hồ sơ đăng ký lên để xem các khoản nợ",
      desc: "Kiểm tra thế chấp và tịch biên được ghi trong hồ sơ đăng ký bất động sản",
      fileRequired: "Hãy chọn file PDF hồ sơ đăng ký",
      nameLabel: "Tên chủ nhà",
      namePlaceholder: "Tên ghi trong hợp đồng",
      nameHint: "Chỉ dùng để so sánh với tên chủ sở hữu trong hồ sơ đăng ký",
      analyze: "Phân tích hồ sơ đăng ký",
      privacyNote: "File PDF gốc và tên chủ nhà sẽ bị xóa ngay khi phân tích xong",
      reading: "Đang đọc hồ sơ đăng ký",
      toDefaulter: "Đến tra cứu tên chủ nhà trong danh sách",
      otherFile: "Tải file khác lên",
      result: {
        needsCheckTitle: "Có điều cần kiểm tra trước khi ký",
        noIssueTitle: "Đã kiểm tra nội dung ghi trong hồ sơ đăng ký",
        needsCheckChip: "Cần kiểm tra {{count}} mục",
        issuedAt: "Thời điểm xem · {{date}}",
        pending:
          "Hồ sơ đăng ký này có hồ sơ đăng ký đang được xử lý. Hãy lấy bản mới sau khi xử lý xong và kiểm tra lại.",
        sourceMismatch:
          "Phần tóm tắt và nội dung chính không khớp. Hãy tự kiểm tra hồ sơ đăng ký gốc.",
        address: {
          title: "Địa chỉ chi tiết có khớp không",
          matched: "Địa chỉ trong hồ sơ đăng ký khớp với địa chỉ chi tiết bạn nhập",
          notMatched:
            "Địa chỉ trong hồ sơ đăng ký khác với địa chỉ bạn nhập, hoặc không xác nhận được tòa · phòng",
        },
        ownership: {
          title: "Chủ nhà · quyền sở hữu",
          MATCHED: "Chủ nhà trong hợp đồng trùng tên với chủ sở hữu trong hồ sơ đăng ký",
          NOT_MATCHED: "Chủ nhà trong hợp đồng khác tên với chủ sở hữu trong hồ sơ đăng ký",
          NOT_PROVIDED: "Bạn chưa nhập tên chủ nhà nên chưa so sánh",
          NO_REGISTRY: "Không có hồ sơ đăng ký để so sánh",
          trust:
            "Có ghi nhận ủy thác. Không thể cho thuê nếu không có sự đồng ý của công ty ủy thác",
          noTrust: "Không có ghi nhận ủy thác",
        },
        mortgage: {
          title: "Thế chấp · nợ được trả trước bạn",
          none: "Không có thế chấp nào được ghi",
          some: "{{count}} khoản thế chấp · tổng số tiền bảo đảm tối đa {{total}}",
          item: "Thứ tự {{rank}} · tiếp nhận {{date}} · {{amount}}",
          unknownAmount: "Cần kiểm tra số tiền",
        },
        restriction: {
          title: "Tịch biên · tịch biên tạm thời",
          none: "Không có tịch biên hay tịch biên tạm thời nào được ghi",
          some: "Có {{count}} ghi nhận",
          item: "{{type}} · tiếp nhận {{date}}",
          ask: "Hãy hỏi môi giới và chủ nhà trước khi ký. Bạn tự quyết định.",
          SEIZURE: "Tịch biên",
          PROVISIONAL_SEIZURE: "Tịch biên tạm thời",
          AUCTION: "Quyết định bắt đầu đấu giá",
          LEASEHOLD_REGISTRATION: "Đăng ký quyền thuê",
        },
      },
      failed: {
        title: "Không đọc được hồ sơ đăng ký",
        kept: "Tên và địa chỉ bạn nhập vẫn còn trên màn hình này",
        REGISTRY_NO_TEXT:
          "File PDF này không có chữ (là ảnh quét). Hãy tải nguyên file PDF bạn đã xem trên Văn phòng Đăng ký Internet (iros.go.kr).",
        REGISTRY_NOT_REGISTRY:
          "Có vẻ đây không phải file PDF giấy chứng nhận toàn bộ nội dung đăng ký. Hãy chọn lại file.",
        REGISTRY_PARSE_FAILED:
          "Không đọc được định dạng hồ sơ đăng ký. Hãy tự kiểm tra hồ sơ đăng ký gốc.",
        REGISTRY_NOT_PDF: "Chỉ có thể tải lên file PDF.",
        FILE_TOO_LARGE: "Chỉ có thể tải lên file từ 10MB trở xuống.",
        unknown: "Hãy thử lại sau giây lát.",
      },
    },
  },
  rentConversion: {
    title: "Kiểm tra tỷ lệ chuyển đổi jeonse sang thuê tháng",
    intro:
      "Cho biết tiền thuê hằng tháng là bao nhiêu nếu chuyển jeonse theo tỷ lệ chuyển đổi luật định.",
    jeonseLabel: "Giá jeonse (10.000 KRW)",
    jeonsePlaceholder: "VD: 30000",
    depositLabel: "Tiền bảo đảm (10.000 KRW) (phần còn lại sau khi chuyển)",
    depositPlaceholder: "VD: 3000",
    depositNotLess: "Tiền bảo đảm phải nhỏ hơn giá jeonse",
    links: {
      naverLand: "Naver Pay Bất động sản",
      zigbang: "Zigbang",
      dabang: "Dabang",
    },
    resultLabel: "Tiền thuê tháng theo tỷ lệ chuyển đổi luật định {{rate}}%",
    monthly: "{{amount}} KRW",
    empty: "Hãy nhập số tiền",
    formula: "Tiền thuê tháng = tỷ lệ (%) × (jeonse − tiền bảo đảm) ÷ 12",
    legal: {
      title: "Số tiền này có hiệu lực pháp lý không?",
      chip: "Tham khảo",
      newTitle: "Hợp đồng mới — không có hiệu lực pháp lý",
      newDesc:
        "Tỷ lệ luật định <em>không áp dụng cho hợp đồng mới.</em> Tiền thuê cao hơn số này không phạm luật. Chỉ dùng làm con số tham khảo khi so sánh với giá xung quanh.",
      duringTitle: "Thay đổi trong thời hạn hợp đồng hoặc khi gia hạn — mức trần luật định",
      duringDesc:
        "Nếu chuyển một phần tiền bảo đảm sang tiền thuê tháng trong thời hạn hợp đồng hoặc khi gia hạn, chủ nhà không được thu cao hơn số tiền này (Luật Bảo vệ Thuê nhà ở, Điều 7-2).",
    },
    caution: {
      title: "Lưu ý",
      compare: "Hãy đặt số tiền này cạnh tiền thuê của các căn tương tự gần đó để so sánh.",
      negotiate:
        "Nếu tiền thuê cao hơn nhiều, bạn có thể hỏi môi giới hoặc chủ nhà lý do và đề nghị điều chỉnh. Ký hay không là do bạn quyết định.",
      baseRate:
        "Tỷ lệ luật định = lãi suất cơ bản của Ngân hàng Hàn Quốc ({{base}}%, quyết định ngày {{date}}) + 2%p. Thay đổi khi lãi suất cơ bản thay đổi.",
    },
    privacyNote: "Số tiền bạn nhập không được lưu",
    done: "Đã hiểu · Bước tiếp theo",
  },
  landlordTax: {
    title: "Kiểm tra thuế\nchủ nhà còn nợ",
    intro:
      "Nếu nhà bị đấu giá khi chủ nhà còn nợ thuế, khoản thuế nợ có thể được trả trước tiền bảo đảm của bạn. Người thuê không thể tự xem thuế của chủ nhà, nên hãy yêu cầu xem giấy chứng nhận trước khi ký.",
    dutyTitle: "Giấy tờ chủ nhà phải cho xem",
    dutyChip: "Bắt buộc kiểm tra",
    dutyDesc:
      "Theo Luật Bảo vệ Thuê nhà ở (Điều 3-7), khi ký hợp đồng chủ nhà phải cho người thuê xem <em>giấy chứng nhận nộp thuế quốc gia</em> và <em>giấy chứng nhận nộp thuế địa phương</em> (giấy chứng nhận đã nộp đủ thuế).",
    howTitle: "Cách kiểm tra",
    askTitle: "Yêu cầu xem giấy chứng nhận đã nộp đủ thuế",
    askDesc:
      "Thông qua môi giới, hãy yêu cầu chủ nhà mang giấy chứng nhận đã nộp đủ thuế quốc gia · địa phương còn hiệu lực vào ngày ký.",
    issueWhere: "Chủ nhà có thể lấy ngay tại đây",
    issue: {
      hometax: "Nơi chủ nhà lấy giấy chứng nhận nộp thuế quốc gia",
      gov24: "Nơi chủ nhà lấy giấy chứng nhận nộp thuế quốc gia · địa phương",
      wetax: "Nơi chủ nhà lấy giấy chứng nhận nộp thuế địa phương",
    },
    consentTitle: "Nhận sự đồng ý cho xem thay cho giấy chứng nhận",
    consentDesc:
      "Thay cho giấy chứng nhận, chủ nhà có thể đồng ý cho bạn xem thuế còn nợ. Khi đó bạn có thể đến cơ quan thuế hoặc ủy ban thành phố · huyện · quận để tự xem.",
    unpaidTitle: "Nếu có thuế còn nợ",
    unpaidDesc:
      "Bạn có thể hỏi môi giới · chủ nhà số tiền và khi nào sẽ nộp, rồi yêu cầu ghi vào điều khoản đặc biệt của hợp đồng. Có ký hay không là do bạn quyết định.",
    disclaimer: "※ Thông tin chỉ để tham khảo, không thay thế hiệu lực pháp lý.",
    done: "Xong",
    toTimeline: "Về dòng thời gian",
  },
  defaulter: {
    done: "Xong",
    title: "Tìm tên chủ nhà trong danh sách công khai",
    desc: "So sánh tên với danh sách người thường xuyên không trả nợ do Tổng công ty Bảo lãnh Nhà ở và Đô thị Hàn Quốc (HUG) công bố.",
    nameLabel: "Tên chủ nhà ghi trong hợp đồng",
    namePlaceholder: "Tên người hoặc tên công ty",
    search: "Tìm trong danh sách",
    searching: "Đang kiểm tra danh sách. Thường mất 3–6 giây.",
    privacy: "Chúng tôi không lưu tên bạn nhập",
    matchedTitle: "Danh sách có người trùng tên",
    sameName: "Có thể là người khác trùng tên",
    corporation: "Pháp nhân",
    age: "{{age}} tuổi",
    notMatchedTitle: "Không tìm thấy người trùng tên trong danh sách",
    notGuaranteed:
      "Không có tên trong danh sách không bảo đảm chủ nhà có khả năng trả lại tiền bảo đảm",
    baseDate: "Danh sách tính đến {{date}} · Tổng công ty Bảo lãnh Nhà ở và Đô thị Hàn Quốc (HUG)",
    unavailableTitle: "Không kiểm tra được danh sách",
    unavailableDesc:
      "Máy chủ của cơ quan không phản hồi. Điều này không có nghĩa là tên không có trong danh sách.",
    officialLink: "Tự kiểm tra trên trang web của HUG",
    searchAnother: "Tìm tên khác",
    toTimeline: "Về dòng thời gian",
  },
  me: {
    title: "Thông tin của tôi",
    loading: "Đang tải thông tin của bạn",
    loadError: "Không tải được thông tin của bạn",
    saveError: "Không lưu được. Hãy thử lại sau giây lát",
    signedOutDesc:
      "Đăng nhập để lưu biệt danh, ngôn ngữ, cài đặt thông báo và tiếp tục xem trên thiết bị khác.",
    login: "Đăng nhập",
    greeting: "{{nickname}}",
    editNickname: "Đổi biệt danh",
    nicknameLabel: "Biệt danh",
    nicknameHint: "1–20 ký tự. Không cần là tên thật",
    cancel: "Hủy",
    save: "Lưu",
    language: "Ngôn ngữ",
    foreigner: "Tôi là người nước ngoài",
    foreignerDesc:
      "Bật lên để thêm việc khai báo thay đổi nơi ở (trong 15 ngày) vào dòng thời gian",
    notification: "Thông báo",
    notificationDesc: "Nhắc bạn lúc 20:00 ngày hôm trước và 08:00 ngày đến hạn",
    notStoredTitle: "Những gì chúng tôi không lưu",
    notStoredDesc:
      "Chúng tôi không lưu file PDF hồ sơ đăng ký gốc và nguyên văn cuộc trò chuyện KakaoTalk. Chỉ giữ các giá trị cần để kiểm tra và xóa bản gốc ngay.",
    logout: "Đăng xuất",
    withdraw: "Xóa toàn bộ dữ liệu của tôi",
  },
  withdraw: {
    title: "Xóa toàn bộ dữ liệu của tôi",
    desc: "Khi rời đi, thông tin dưới đây sẽ bị xóa ngay và không thể khôi phục.",
    items: {
      contract: "Thông tin hợp đồng (địa chỉ · tiền bảo đảm · ngày)",
      schedule: "Lịch và dòng thời gian của tôi",
      tasks: "Đánh dấu việc đã làm",
      registry: "Kết quả kiểm tra hồ sơ đăng ký",
      push: "Thông tin thiết bị nhận thông báo",
    },
    browser: "Dữ liệu AnsimZip còn trong trình duyệt này cũng sẽ bị xóa.",
    confirm: "Tôi hiểu mọi thứ sẽ bị xóa",
    submit: "Xóa tất cả và rời đi",
    back: "Quay lại",
    note: "Nếu đăng nhập lại, bạn sẽ bắt đầu với tài khoản mới",
    failed: "Không xóa được. Hãy thử lại sau giây lát",
    signedOut: "Chỉ có thể xóa khi đang đăng nhập.",
  },
  after: {
    timeline: {
      title: "Dòng thời gian sau khi ký",
      heading: "Việc cần làm sau khi trả số tiền còn lại",
      now: "Việc cần làm ngay",
      deadline: "Trước {{date}}",
      emptyEvents: "Thêm lịch như ngày chuyển nhà, chúng sẽ hiện ở đây",
    },
    effective: {
      title: "Khai báo chuyển đến có hiệu lực từ 0 giờ ngày hôm sau",
      desc: "Thế chấp ngân hàng có hiệu lực ngay trong ngày được đăng ký. Vì khoảng trống một ngày đó, hãy khai báo ngay ngày trả số tiền còn lại và xem lại hồ sơ đăng ký vào ngày hôm sau.",
      from: "Hiệu lực của tôi bắt đầu: 0 giờ ngày {{date}}",
    },
    detail: {
      deadline: "Hạn theo luật · trước {{date}}",
      dateLabel: "Ngày đã khai báo",
      dateGuest: "Đăng nhập để lưu ngày khai báo, chúng tôi sẽ tính ngày hiệu lực bắt đầu.",
      dateFuture: "Không thể nhập ngày chưa đến. Hãy nhập ngày bạn đã khai báo xong.",
      dateHint: "Ngày bạn thực sự khai báo xong. Không thể chọn ngày sau hôm nay.",
      notYet:
        "Ngày dự kiến ({{date}}) chưa đến. Sau khi khai báo xong, hãy nhập ngày đó và bấm 'Xong'.",
      done: "Xong",
      legal:
        "Đây không phải tư vấn pháp lý. Nếu chưa rõ, hãy hỏi trung tâm hành chính phường hoặc cơ quan liên quan",
    },
    MOVE_IN_REPORT: {
      title: "Khai báo chuyển đến ngay\nngày trả số tiền còn lại",
      intro:
        "Phải khai báo chuyển đến thì mới có quyền bảo vệ tiền bảo đảm (quyền đối kháng). Quyền này bắt đầu từ 0 giờ ngày hôm sau khi khai báo, nên càng sớm càng tốt.",
      payTitle: "Trả số tiền còn lại và nhận chìa khóa",
      payDesc: "Sau khi trả số tiền còn lại, kiểm tra bạn đã có thể vào ở chưa.",
      reportTitle: "Khai báo chuyển đến",
      reportDesc:
        "Làm trực tuyến trên Government24 (gov.kr), hoặc mang giấy tờ tùy thân đến trung tâm hành chính phường nơi địa chỉ mới. Hạn theo luật là 14 ngày sau khi chuyển đến, nhưng hiệu lực bắt đầu từ ngày hôm sau khi khai báo, nên tốt nhất là làm ngay ngày trả số tiền còn lại.",
      dateTitle: "Nhập ngày đã khai báo",
      dateDesc:
        "Nếu nhập, chúng tôi sẽ đặt ngày hiệu lực bắt đầu và ngày xem lại hồ sơ đăng ký vào hôm sau ngày chuyển đến.",
    },
    RESIDENCE_CHANGE_REPORT: {
      title: "Khai báo thay đổi nơi ở\ntrong 15 ngày sau khi chuyển",
      intro:
        "Người nước ngoài khai báo thay đổi nơi ở thay cho khai báo chuyển đến. Khai báo này có hiệu lực như khai báo chuyển đến (Luật Quản lý Xuất nhập cảnh, Điều 88-2). Hiệu lực bắt đầu từ 0 giờ ngày hôm sau khi khai báo.",
      reportTitle: "Khai báo thay đổi nơi ở",
      reportDesc:
        "Làm trực tuyến trên HiKorea (hikorea.go.kr), hoặc mang thẻ đăng ký người nước ngoài đến trung tâm hành chính phường hoặc cơ quan xuất nhập cảnh · người nước ngoài nơi địa chỉ mới.",
      dateTitle: "Nhập ngày đã khai báo",
      dateDesc:
        "Nếu nhập, chúng tôi sẽ đặt ngày hiệu lực bắt đầu và ngày xem lại hồ sơ đăng ký vào hôm sau ngày chuyển đến.",
    },
    LEASE_REPORT: {
      title: "Khai báo hợp đồng thuê\ntrong 30 ngày sau khi ký",
      intro:
        "Khi khai báo hợp đồng thuê, hợp đồng sẽ tự động được đóng dấu ngày xác nhận. Khi có cả khai báo chuyển đến và ngày xác nhận, dù nhà bị đấu giá bạn vẫn có quyền nhận lại tiền bảo đảm theo thứ tự ưu tiên.",
      targetTitle: "Xem có phải khai báo không",
      targetDesc:
        "Hợp đồng có tiền bảo đảm trên 60 triệu won hoặc tiền thuê tháng trên 300.000 won phải khai báo. Nếu việc này hiện trên dòng thời gian, hợp đồng của bạn phải khai báo.",
      reportTitle: "Khai báo hợp đồng thuê",
      reportDesc:
        "Làm trực tuyến trên Hệ thống Quản lý Giao dịch Bất động sản (rtms.molit.go.kr) hoặc tại trung tâm hành chính phường. Nếu nộp hợp đồng có chữ ký của cả bạn và chủ nhà thì chỉ cần một người khai báo.",
      stampTitle: "Kiểm tra ngày xác nhận",
      stampDesc:
        "Sau khi khai báo, xem kết quả khai báo hoặc hợp đồng để chắc chắn đã có ngày xác nhận.",
    },
    DEPOSIT_GUARANTEE: {
      title: "Tham gia bảo lãnh hoàn trả\nđể nhận lại tiền bảo đảm",
      intro:
        "Khi tham gia bảo lãnh hoàn trả tiền bảo đảm, nếu hết hợp đồng mà chủ nhà không trả được tiền bảo đảm, cơ quan bảo lãnh sẽ trả thay.",
      conditionTitle: "Xem điều kiện tham gia",
      conditionDesc:
        "Mỗi cơ quan bảo lãnh (HUG · HF · SGI) có điều kiện khác nhau như loại nhà, tiền bảo đảm, tỷ lệ so với giá nhà. Hãy kiểm tra nhà của bạn có đủ điều kiện trước khi đăng ký.",
      applyTitle: "Đăng ký trong thời hạn",
      applyDesc:
        "Phải đăng ký trước khi hết một nửa thời hạn hợp đồng. Bạn cũng có thể làm trên ứng dụng của ngân hàng hoặc cơ quan bảo lãnh.",
    },
    REGISTRY_BEFORE_BALANCE: {
      title: "Xem lại hồ sơ đăng ký\ntrước khi trả số tiền còn lại",
      intro:
        "Kiểm tra xem từ lúc ký đến trước khi trả số tiền còn lại, căn nhà có phát sinh thế chấp mới (khoản nợ lấy nhà làm tài sản bảo đảm) không. Vào ngày trả tiền, hãy kiểm tra bằng hồ sơ đăng ký lấy trước khi chuyển tiền.",
    },
    REGISTRY_AFTER_MOVE_IN: {
      title: "Xem lại hồ sơ đăng ký\nvào hôm sau ngày chuyển đến",
      intro:
        "Khai báo chuyển đến có hiệu lực từ 0 giờ ngày hôm sau, còn thế chấp ngân hàng có hiệu lực ngay trong ngày đăng ký. Hãy kiểm tra bằng hồ sơ đăng ký lấy vào hôm sau xem trong khoảng một ngày đó có phát sinh thế chấp mới không.",
    },
    registry: {
      when: {
        REGISTRY_BEFORE_BALANCE:
          "Ngày {{date}}, trước khi trả số tiền còn lại, tải lên hồ sơ đăng ký lấy trong ngày",
        REGISTRY_AFTER_MOVE_IN: "Ngày {{date}}, tải lên hồ sơ đăng ký lấy trong ngày",
      },
      notYet: {
        REGISTRY_BEFORE_BALANCE:
          "Ngày trả số tiền còn lại ({{date}}) chưa đến. Bạn có thể tải lên bây giờ, nhưng phải lấy lại một lần nữa vào ngày trả tiền mới thấy được các ghi nhận trong khoảng thời gian đó.",
        REGISTRY_AFTER_MOVE_IN:
          "Ngày kiểm tra ({{date}}) chưa đến. Bạn có thể tải lên bây giờ, nhưng phải lấy lại một lần nữa vào ngày đó mới thấy được các ghi nhận phát sinh trong ngày chuyển đến.",
      },
      lastResult: "Xem lại kết quả trước",
      analyze: "Phân tích hồ sơ đăng ký",
      pdfNote: "File PDF đã tải lên sẽ bị xóa ngay sau khi phân tích",
      freshFile: "Tải lên hồ sơ đăng ký lấy hôm nay",
      toTimeline: "Về dòng thời gian",
      ask: "Soạn câu hỏi cho môi giới",
      askDraft:
        "Một khoản thế chấp mới xuất hiện mà trước khi ký hợp đồng không có trong hồ sơ đăng ký. Tôi muốn hỏi khoản này được lập khi nào và vì sao.",
      checkedDone: "Tôi đã hỏi môi giới · chủ nhà",
      retryFinish: "Lưu hoàn thành lại",
      autoFinishFailed:
        "Bạn đã xem kết quả nhưng chưa lưu được trạng thái hoàn thành. Hãy bấm 'Lưu hoàn thành lại'.",
      failedKept: "Dòng thời gian và kết quả trước vẫn còn",
      guestTitle: "Đăng nhập để so sánh",
      guestDesc:
        "So sánh với hồ sơ đăng ký bạn đã tải lên trước khi ký để tìm khoản vay mới. Để so sánh cần lưu kết quả, nên bạn cần đăng nhập.",
      login: "Đăng nhập và tải hồ sơ đăng ký lên",
      result: {
        needsCheckTitle: {
          REGISTRY_BEFORE_BALANCE: "Có điều cần kiểm tra trước khi trả số tiền còn lại",
          REGISTRY_AFTER_MOVE_IN: "Có điều cần kiểm tra vào hôm sau ngày chuyển đến",
        },
        noIssueTitle: "Không có khoản vay nào được tiếp nhận sau ngày ký",
        base: "So sánh với · ngày ký",
        noBase:
          "Không so sánh được vì không có hồ sơ đăng ký trước khi ký của cùng căn nhà. Nếu có thế chấp được ghi, chúng tôi sẽ hiện là cần kiểm tra.",
        stale:
          "Đây là hồ sơ đăng ký lấy ngày {{date}}. Các ghi nhận sau ngày đó không hiện. Hãy lấy lại hôm nay và tải lên.",
        staleUnknown:
          "Không đọc được ngày lấy hồ sơ đăng ký. Để xem các ghi nhận trong khoảng thời gian đó, hãy lấy lại hôm nay và tải lên.",
        loanTitle: "Khoản vay được tiếp nhận sau ngày ký",
        loanItem: "Tiếp nhận {{date}} · số tiền bảo đảm tối đa {{amount}}",
        loanAsk: {
          REGISTRY_BEFORE_BALANCE:
            "Hãy hỏi môi giới · chủ nhà trước khi trả số tiền còn lại. Bạn tự quyết định.",
          REGISTRY_AFTER_MOVE_IN:
            "Hãy hỏi môi giới · chủ nhà và tự kiểm tra hồ sơ đăng ký gốc. Bạn tự quyết định.",
        },
        loanNone: "Không có thế chấp mới nào chưa có trong hồ sơ đăng ký trước khi ký",
      },
    },
  },
  easy: {
    title: {
      REPHRASE: "Đổi sang thuật ngữ nhà đất",
      INTERPRET: "Giải thích thuật ngữ nhà đất",
    },
    desc: {
      REPHRASE: "Chuyển điều bạn muốn nói sang thuật ngữ nhà đất",
      INTERPRET: "Giải thích tin nhắn nhà đất khó hiểu cho dễ hiểu",
    },
    modeLabel: "Bạn cần gì",
    mode: {
      REPHRASE: "Đổi thuật ngữ",
      INTERPRET: "Giải thích thuật ngữ",
    },
    inputLabel: {
      REPHRASE: "Điều người thuê nhà muốn nói",
      INTERPRET: "Tin nhắn từ người môi giới hoặc chủ nhà",
    },
    placeholder: {
      REPHRASE: "Ví dụ: Hết hợp đồng tôi muốn chuyển đi và nhận lại tiền đặt cọc an toàn",
      INTERPRET: "Ví dụ: Vui lòng khôi phục nguyên trạng căn nhà trước ngày hết hạn",
    },
    count: "{{length}} / {{max}} ký tự",
    submit: {
      REPHRASE: "Chuyển đổi",
      INTERPRET: "Giải thích",
    },
    resultTitle: {
      REPHRASE: "Cách nói bằng thuật ngữ nhà đất",
      INTERPRET: "Giải thích dễ hiểu",
    },
    example: {
      REPHRASE: {
        in: "Hết hợp đồng tôi muốn chuyển đi và nhận lại tiền đặt cọc an toàn.",
        out: "Thông báo từ chối gia hạn do hợp đồng thuê hết hạn và yêu cầu hoàn trả tiền đặt cọc thuê nhà",
      },
      INTERPRET: {
        in: "Chúng tôi thông báo từ chối gia hạn hợp đồng thuê khi hết hạn. Vui lòng khôi phục nguyên trạng căn nhà trước ngày hết hạn và thỏa thuận lịch bàn giao.",
        out: "Nghĩa là hợp đồng hết hạn thì họ không gia hạn và muốn bạn chuyển đi. Khi đi, bạn trả nhà như lúc mới vào (khôi phục nguyên trạng) và cùng thỏa thuận ngày dọn đi (bàn giao nhà).",
      },
    },
    rephraseKorean:
      "Đây là tin nhắn gửi chủ nhà hoặc người môi giới nên sẽ được viết bằng tiếng Hàn.",
    disclaimer: "Chỉ để tham khảo. Không có hiệu lực pháp lý",
    copy: "Sao chép",
    copied: "Đã sao chép",
    copyManually: "Không thể tự sao chép. Hãy nhấn giữ đoạn chữ để sao chép.",
    remaining: "Hôm nay còn {{count}} lần",
    privacy:
      "Nội dung của bạn được gửi tới AI của Google (Gemini) để nhận câu trả lời. Tên, số điện thoại, số tài khoản được che và không được lưu, nhưng đừng nhập thông tin cá nhân như số định danh.",
    tooLong: "Bạn có thể viết tối đa 200 ký tự. Hãy rút ngắn lại.",
    empty: "Hãy nhập nội dung",
    error: {
      RATE_LIMITED: "Bạn đã dùng hết 10 lần hôm nay. Sau 12 giờ đêm bạn có thể dùng lại.",
      AI_QUOTA_EXCEEDED: "Hôm nay đã hết lượt sử dụng. Hãy thử lại vào ngày mai.",
      failed: "Không nhận được câu trả lời. Hãy thử lại sau ít phút.",
    },
    signedOut: {
      title: "Đăng nhập để sử dụng",
      desc: "Mỗi người được dùng AI 10 lần mỗi ngày nên bạn cần đăng nhập.",
      exampleLabel: "Cách chúng tôi giúp bạn",
      login: "Đăng nhập",
    },
    loadError: "Không tải được số lần còn lại",
  },
} satisfies Resource;

export default vi;

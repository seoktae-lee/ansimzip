// 계약 전 · 계약 후 · 내 정보 · 온보딩 · 쉬운 말 화면 영어 문구.
// 공통 · 계약 중 · 일정관리 문구(en.ts)와 파일을 나눠, 두 사람이 같은 파일을 동시에 고치다 충돌하지 않게 한다.
// 키 구조는 ko.ts 와 같다. 기관 · 법 이름은 처음 나올 때 영어 설명을 붙인다.
import type { Resource } from "@/i18n";

const en = {
  onboarding: {
    title: "Hello,\nwelcome",
    nativeTitle: "Your first lease,\nyou're not alone",
    nativeIntro: "We'll walk you through what to check, from before signing to moving in.",
    features: "What AnsimZip helps you check",
    before: "Before signing",
    clauses: "Standard clauses",
    dates: "Important dates",
    balance: "Before final payment",
    who: "Korean citizen or foreign resident",
    korean: "Korean citizen",
    foreigner: "Foreign resident",
    language: "Select language",
  },
  before: {
    toTimeline: "Back to timeline",
    address: {
      label: "Home address",
      placeholder: "Search by road name or lot number address",
      change: "Change",
      empty: "No results found",
      dong: "Building (dong)",
      ho: "Unit (ho)",
    },
    price: {
      title: "See what % of the official\nprice your deposit is",
      desc: "We put the government's official price next to your deposit and only calculate the ratio",
      houseTypeLabel: "Home type",
      houseType: {
        VILLA: "Villa (low-rise)",
        APARTMENT: "Apartment",
        OFFICETEL: "Officetel",
      },
      officetelHint:
        "For officetels, we use the National Tax Service standard price instead of the official price",
      depositLabel: "Deposit (in 10,000 KRW)",
      depositPlaceholder: "e.g. 20000",
      depositPreview: "KRW {{amount}}",
      areaLabel: "Exclusive area (㎡, optional)",
      areaPlaceholder: "Area written in your contract",
      areaHint: "If you enter it, we only show sales of a similar size",
      search: "Calculate ratio",
      searching: "Loading official prices and actual sales",
      privacyNote: "We don't save the address or deposit you enter",
      ratioLabel: "Deposit ÷ {{priceName}}",
      deposit: "My deposit",
      baseYear: "{{year}} {{priceName}}",
      priceName: {
        PUBLIC_HOUSING_PRICE: "official multi-unit housing price",
        NTS_STANDARD_PRICE: "National Tax Service standard price",
      },
      priceNote: {
        PUBLIC_HOUSING_PRICE:
          "The official price is set and announced by the government every year, so it differs from the market price. Look at the ratio and decide for yourself.",
        NTS_STANDARD_PRICE:
          "The standard price is set by the National Tax Service every January 1 to calculate taxes, so it differs from the market price. Look at the ratio and decide for yourself.",
      },
      notFoundTitle: {
        PUBLIC_HOUSING_PRICE: "We couldn't find the official price for this home",
        NTS_STANDARD_PRICE: "We couldn't find the standard price for this officetel",
      },
      notFoundDesc: {
        PUBLIC_HOUSING_PRICE:
          "The building or unit may be written differently from the official data, or it may be a new building that hasn't been priced yet. Check the building and unit again, or search the Real Estate Price Notification site (realtyprice.kr) yourself.",
        NTS_STANDARD_PRICE:
          "The building or unit may be written differently from the National Tax Service data, or the building may have been built after January 1 this year. Check the building and unit again, or search on Hometax yourself.",
      },
      unavailableTitle: {
        PUBLIC_HOUSING_PRICE: "We couldn't load the official price",
        NTS_STANDARD_PRICE: "We couldn't load the standard price",
      },
      unavailableDesc: {
        PUBLIC_HOUSING_PRICE:
          "The agency's server isn't responding. This does not mean there is no official price.",
        NTS_STANDARD_PRICE:
          "We're still preparing the standard price data. This does not mean there is no standard price.",
      },
      candidatesTitle: "There are several rows for the same unit",
      candidatesDesc:
        "The National Tax Service data has several rows for the same unit with different values. Choose the row whose floor and area match your contract.",
      candidateHo: "Unit {{ho}}",
      candidateArea: "Exclusive {{exclusive}}㎡ · shared {{shared}}㎡",
      hometaxStandardPrice: "Find the officetel standard price yourself",
      failedTitle: "We couldn't look it up",
      failedKept: "The address and deposit you entered are still on this screen",
      tradesTitle: "Sales in the same building",
      tradesPeriod: "{{from}} – {{to}} · Ministry of Land actual sale prices",
      tradesEmpty: "No sales were reported in this building during this period",
      tradeFloor: "Floor {{floor}}",
      tradeBasement: "Basement {{floor}}",
      tradeArea: "{{area}}㎡",
      tradesNote:
        "These are prices for buying and selling the home, not rental deposits. Cancelled sales are excluded.",
      done: "Done",
      searchAnother: "Check another home",
    },
    timeline: {
      heading: "Before you sign",
      first: "Do this first",
      preparing: "Coming soon",
      laterTitle: "Appears once you add your contract and balance dates",
      laterDesc:
        "Balance payment D-Day · move-in report takes effect (00:00 the next day) · registry recheck · foreign residents' change of residence report",
    },
    registry: {
      title: "Upload the property registry to check debts",
      desc: "We check mortgages and seizures recorded on the property registry",
      fileRequired: "Please choose the property registry PDF",
      nameLabel: "Landlord's name",
      namePlaceholder: "Name written in the contract",
      nameHint: "Used only to compare with the owner's name on the registry",
      analyze: "Analyze registry",
      privacyNote:
        "The original PDF and the landlord's name are deleted as soon as the analysis ends",
      reading: "Reading the property registry",
      toDefaulter: "Go to landlord name list check",
      otherFile: "Upload another file",
      result: {
        needsCheckTitle: "There are things to check before you sign",
        noIssueTitle: "We checked what is recorded on the registry",
        needsCheckChip: "{{count}} to check",
        issuedAt: "Viewed at · {{date}}",
        pending:
          "A registration application is still being processed on this registry. Get a new copy after it is done and check again.",
        sourceMismatch:
          "The summary and the main record don't match. Check the original registry yourself.",
        address: {
          title: "Detailed address match",
          matched: "The registry address matches the detailed address you entered",
          notMatched:
            "The registry address differs from what you entered, or we couldn't confirm the building and unit",
        },
        ownership: {
          title: "Landlord · ownership",
          MATCHED: "The landlord in the contract has the same name as the owner on the registry",
          NOT_MATCHED:
            "The landlord in the contract has a different name from the owner on the registry",
          NOT_PROVIDED: "You didn't enter the landlord's name, so we didn't compare",
          NO_REGISTRY: "There is no registry to compare with",
          trust:
            "There is a trust record. The home can't be rented out without the trust company's consent",
          noTrust: "No trust record",
        },
        mortgage: {
          title: "Mortgages · debts paid before you",
          none: "No mortgages are recorded",
          some: "{{count}} mortgage(s) · total maximum secured amount {{total}}",
          item: "No. {{rank}} · filed {{date}} · {{amount}}",
          unknownAmount: "Amount needs checking",
        },
        restriction: {
          title: "Seizure · provisional seizure",
          none: "No seizures or provisional seizures are recorded",
          some: "{{count}} record(s) found",
          item: "{{type}} · filed {{date}}",
          ask: "Ask the agent and the landlord before you sign. The decision is yours.",
          SEIZURE: "Seizure",
          PROVISIONAL_SEIZURE: "Provisional seizure",
          AUCTION: "Auction started",
          LEASEHOLD_REGISTRATION: "Lease registration",
        },
      },
      failed: {
        title: "We couldn't read the registry",
        kept: "The name and address you entered are still on this screen",
        REGISTRY_NO_TEXT:
          "This PDF has no text (it's a scanned image). Upload the PDF you viewed on the Internet Registry Office (iros.go.kr) as it is.",
        REGISTRY_NOT_REGISTRY:
          "This doesn't look like a full certificate of registered matters PDF. Please choose the file again.",
        REGISTRY_PARSE_FAILED:
          "We couldn't read the registry format. Please check the original registry yourself.",
        REGISTRY_NOT_PDF: "You can only upload PDF files.",
        FILE_TOO_LARGE: "You can only upload files of 10 MB or less.",
        unknown: "Please try again in a moment.",
      },
    },
  },
  rentConversion: {
    title: "Check the jeonse-to-monthly conversion rate",
    intro:
      "See what the monthly rent would be if jeonse were converted at the legal conversion rate.",
    jeonseLabel: "Jeonse price (10,000 KRW)",
    jeonsePlaceholder: "e.g. 30000",
    depositLabel: "Deposit (10,000 KRW) (what stays as deposit after the change)",
    depositPlaceholder: "e.g. 3000",
    depositNotLess: "The deposit must be less than the jeonse price",
    links: {
      naverLand: "Naver Pay Real Estate",
      zigbang: "Zigbang",
      dabang: "Dabang",
    },
    resultLabel: "Monthly rent at the legal conversion rate of {{rate}}%",
    monthly: "KRW {{amount}}",
    empty: "Enter the amounts",
    formula: "Monthly rent = rate (%) × (jeonse − deposit) ÷ 12",
    legal: {
      title: "Is this amount legally binding?",
      chip: "Reference",
      newTitle: "For a new contract — not legally binding",
      newDesc:
        "The legal conversion rate <em>does not apply to new contracts.</em> A higher rent is not illegal. Use it only as a reference number when comparing with nearby prices.",
      duringTitle: "Changing during a contract or at renewal — legal cap",
      duringDesc:
        "If part of the deposit is changed to monthly rent during the contract or at renewal, the landlord cannot charge more than this amount (Housing Lease Protection Act, Article 7-2).",
    },
    caution: {
      title: "Please note",
      compare: "Put this amount side by side with the rent of similar listings nearby and compare.",
      negotiate:
        "If the rent is much higher, you can ask the agent or landlord why and ask for an adjustment. The decision to sign is yours.",
      baseRate:
        "Legal rate = Bank of Korea base rate ({{base}}%, set on {{date}}) + 2%p. It changes when the base rate changes.",
    },
    privacyNote: "The amounts you enter are not saved",
    done: "Got it · Next step",
  },
  landlordTax: {
    title: "Check the landlord's\nunpaid taxes",
    intro:
      "If the home goes to auction while the landlord owes taxes, the unpaid taxes can be paid out before your deposit. Tenants can't see the landlord's taxes directly, so ask to see the certificates before you sign.",
    dutyTitle: "Documents the landlord must show",
    dutyChip: "Must check",
    dutyDesc:
      "Under the Housing Lease Protection Act (Article 3-7), the landlord must show the tenant a <em>national tax payment certificate</em> and a <em>local tax payment certificate</em> (tax clearance certificates) when signing the contract.",
    howTitle: "How to check",
    askTitle: "Ask to see the tax clearance certificates",
    askDesc:
      "Through the agent, ask the landlord to bring national and local tax clearance certificates that are still valid on the contract day.",
    issueWhere: "The landlord can get them right away here",
    issue: {
      hometax: "Where the landlord gets the national tax payment certificate",
      gov24: "Where the landlord gets national and local tax payment certificates",
      wetax: "Where the landlord gets the local tax payment certificate",
    },
    consentTitle: "Get consent to view instead of certificates",
    consentDesc:
      "Instead of certificates, the landlord can agree to let you view their unpaid taxes. Then you can go to the tax office or the city, county or district office and see them yourself.",
    unpaidTitle: "If there are unpaid taxes",
    unpaidDesc:
      "Ask the agent and the landlord how much is owed and when it will be paid, and you can ask them to write it in the special terms of the contract. Whether to sign is up to you.",
    disclaimer: "※ For reference only. This does not replace legal effect.",
    done: "Done",
    toTimeline: "Back to timeline",
  },
  defaulter: {
    done: "Done",
    title: "Search the landlord's name in the public list",
    desc: "We compare the name with the list of habitual defaulters published by the Korea Housing & Urban Guarantee Corporation (HUG).",
    nameLabel: "Landlord's name written in the contract",
    namePlaceholder: "Name or company name",
    search: "Search the list",
    searching: "Checking the list. It usually takes 3–6 seconds.",
    privacy: "We don't save the name you enter",
    matchedTitle: "The same name is on the list",
    sameName: "It may be a different person with the same name",
    corporation: "Company",
    age: "Age {{age}}",
    notMatchedTitle: "We didn't find the same name on the list",
    notGuaranteed:
      "Not being on the list doesn't guarantee that the landlord can return your deposit",
    baseDate: "List as of {{date}} · Korea Housing & Urban Guarantee Corporation (HUG)",
    unavailableTitle: "We couldn't check the list",
    unavailableDesc:
      "The agency's server isn't responding. This does not mean the name is not on the list.",
    officialLink: "Check on the HUG website yourself",
    searchAnother: "Search another name",
    toTimeline: "Back to timeline",
  },
  me: {
    title: "My info",
    loading: "Loading your info",
    loadError: "We couldn't load your info",
    saveError: "We couldn't save it. Please try again in a moment",
    signedOutDesc:
      "Sign in to save your nickname, language and notification settings and continue on other devices.",
    login: "Sign in",
    greeting: "{{nickname}}",
    editNickname: "Change nickname",
    nicknameLabel: "Nickname",
    nicknameHint: "1–20 characters. It doesn't have to be your real name",
    cancel: "Cancel",
    save: "Save",
    language: "Language",
    foreigner: "I'm a foreign resident",
    foreignerDesc:
      "Turn on to add the change of residence report (within 15 days) to your timeline",
    notification: "Notifications",
    notificationDesc: "We'll remind you at 20:00 the day before and 08:00 on the due date",
    notStoredTitle: "What we don't save",
    notStoredDesc:
      "We don't save original property registry PDFs or the original KakaoTalk chats. We keep only the values needed for the check and delete the originals right away.",
    logout: "Sign out",
    withdraw: "Delete all my data",
  },
  withdraw: {
    title: "Delete all my data",
    desc: "If you leave, the information below is deleted right away and can't be restored.",
    items: {
      contract: "My contract info (address · deposit · dates)",
      schedule: "My schedule and timeline",
      tasks: "Completed task marks",
      registry: "Property registry check results",
      push: "Devices that receive notifications",
    },
    browser: "AnsimZip records left in this browser are deleted too.",
    confirm: "I understand everything will be deleted",
    submit: "Delete everything and leave",
    back: "Go back",
    note: "If you sign in again, you'll start with a new account",
    failed: "We couldn't delete it. Please try again in a moment",
    signedOut: "You can only delete your data while signed in.",
  },
  after: {
    timeline: {
      title: "After-contract timeline",
      heading: "After you pay the balance",
      now: "Do now",
      deadline: "By {{date}}",
      emptyEvents: "Add plans like moving day and they'll show up here",
    },
    effective: {
      title: "Your move-in report takes effect at 00:00 the next day",
      desc: "A bank mortgage takes effect on the day it's registered. Because of that one-day gap, report on the day you pay the balance and check the registry again the next day.",
      from: "My protection starts: {{date}} 00:00",
    },
    detail: {
      deadline: "Legal deadline · by {{date}}",
      dateLabel: "Date reported",
      dateGuest:
        "Sign in to save the date you reported, and we'll calculate when your protection starts.",
      dateFuture:
        "You can't enter a date that hasn't come yet. Enter the day you finished reporting.",
      dateHint: "The day you actually finished reporting. Dates after today can't be chosen.",
      notYet:
        "The planned date ({{date}}) hasn't come yet. After you finish reporting, enter that date and tap 'Done'.",
      done: "Done",
      legal:
        "This is not legal advice. If you're unsure, ask the community service center or the relevant office",
    },
    MOVE_IN_REPORT: {
      title: "Report your move-in on\nthe day you pay the balance",
      intro:
        "You need a move-in report to get the power to protect your deposit (opposing power). It starts at 00:00 the day after you report, so the sooner the better.",
      payTitle: "Pay the balance and get the keys",
      payDesc: "After paying the balance, check that you can move into the home.",
      reportTitle: "Report your move-in",
      reportDesc:
        "Do it online on Government24 (gov.kr), or bring your ID to the community service center at your new address. The legal deadline is 14 days after moving in, but protection starts the day after you report, so it's best to do it on the day you pay the balance.",
      dateTitle: "Enter the date you reported",
      dateDesc:
        "If you enter it, we'll set when your protection starts and the date to recheck the registry the day after moving in.",
    },
    RESIDENCE_CHANGE_REPORT: {
      title: "Report your change of residence\nwithin 15 days of moving",
      intro:
        "Foreign residents file a change of residence report instead of a move-in report. It has the same effect as a move-in report (Immigration Act, Article 88-2). It takes effect at 00:00 the day after you report.",
      reportTitle: "Report your change of residence",
      reportDesc:
        "Do it online on HiKorea (hikorea.go.kr), or bring your residence card to the community service center or the immigration office for your new address.",
      dateTitle: "Enter the date you reported",
      dateDesc:
        "If you enter it, we'll set when your protection starts and the date to recheck the registry the day after moving in.",
    },
    LEASE_REPORT: {
      title: "Report your lease within\n30 days of signing",
      intro:
        "When you report your lease, your contract automatically gets a fixed date stamp. With both a move-in report and a fixed date, you have the right to get your deposit back in order of priority even if the home goes to auction.",
      targetTitle: "Check if you need to report",
      targetDesc:
        "Contracts with a deposit over KRW 60 million or monthly rent over KRW 300,000 must be reported. If this task appears on your timeline, your contract must be reported.",
      reportTitle: "Report your lease",
      reportDesc:
        "Do it online on the Real Estate Transaction Management System (rtms.molit.go.kr) or at a community service center. If you submit a contract signed by both you and the landlord, only one person needs to report.",
      stampTitle: "Check the fixed date",
      stampDesc:
        "After reporting, check the report result or your contract to see that the fixed date was added.",
    },
    DEPOSIT_GUARANTEE: {
      title: "Get deposit return guarantee\nto get your deposit back",
      intro:
        "With deposit return guarantee, if the landlord can't return your deposit when the lease ends, the guarantee agency pays it back instead.",
      conditionTitle: "Check the conditions",
      conditionDesc:
        "Each guarantee agency (HUG · HF · SGI) has different conditions, such as home type, deposit and the ratio to the home price. Check whether your home qualifies before applying.",
      applyTitle: "Apply before the deadline",
      applyDesc:
        "You must apply before half of the lease period has passed. You can also do it in a bank or guarantee agency app.",
    },
    REGISTRY_BEFORE_BALANCE: {
      title: "Check the registry again\nbefore paying the balance",
      intro:
        "Check that no new mortgage (a debt secured by the home) was added between signing and paying the balance. On the day you pay, check with a registry copy taken before you send the money.",
    },
    REGISTRY_AFTER_MOVE_IN: {
      title: "Check the registry again\nthe day after moving in",
      intro:
        "A move-in report takes effect at 00:00 the next day, but a bank mortgage takes effect the day it's registered. Check with a registry copy taken the next day that no new mortgage was added in between.",
    },
    registry: {
      when: {
        REGISTRY_BEFORE_BALANCE:
          "On {{date}}, before paying the balance, upload a registry copy taken that day",
        REGISTRY_AFTER_MOVE_IN: "On {{date}}, upload a registry copy taken that day",
      },
      notYet: {
        REGISTRY_BEFORE_BALANCE:
          "The balance date ({{date}}) hasn't come yet. You can upload now, but you'll only see records made in between if you get a new copy on the day you pay.",
        REGISTRY_AFTER_MOVE_IN:
          "The check date ({{date}}) hasn't come yet. You can upload now, but you'll only see records made on your move-in day if you get a new copy on that day.",
      },
      lastResult: "See last result again",
      analyze: "Analyze registry",
      pdfNote: "The uploaded PDF is deleted right after the analysis",
      freshFile: "Upload a registry copy taken today",
      toTimeline: "Back to timeline",
      ask: "Write a question for the agent",
      askDraft:
        "A new mortgage that was not on the registry before the contract has appeared. I want to ask when and why it was set up.",
      checkedDone: "I checked with the agent and landlord",
      retryFinish: "Save as done again",
      autoFinishFailed:
        "You've seen the result, but we couldn't save it as done. Tap 'Save as done again'.",
      failedKept: "Your timeline and last results are still there",
      guestTitle: "Sign in to compare",
      guestDesc:
        "We compare with the registry you uploaded before signing to find new loans. To compare, we need to save the result, so you need to sign in.",
      login: "Sign in and upload registry",
      result: {
        needsCheckTitle: {
          REGISTRY_BEFORE_BALANCE: "There are things to check before paying the balance",
          REGISTRY_AFTER_MOVE_IN: "There are things to check the day after moving in",
        },
        noIssueTitle: "No loans were filed after the contract date",
        base: "Compared with · contract date",
        noBase:
          "We couldn't compare because there is no pre-contract registry for the same home. If any mortgages are recorded, we show them as needing a check.",
        stale:
          "This registry was taken on {{date}}. Records made after that aren't shown. Get a new copy today and upload it.",
        staleUnknown:
          "We couldn't read when this registry was taken. To see records made in between, get a new copy today and upload it.",
        loanTitle: "Loans filed after the contract date",
        loanItem: "Filed {{date}} · maximum secured amount {{amount}}",
        loanAsk: {
          REGISTRY_BEFORE_BALANCE:
            "Ask the agent and the landlord before paying the balance. The decision is yours.",
          REGISTRY_AFTER_MOVE_IN:
            "Ask the agent and the landlord, and check the original registry yourself. The decision is yours.",
        },
        loanNone: "No new mortgages that weren't on the pre-contract registry",
      },
    },
  },
  easy: {
    title: {
      REPHRASE: "Real estate wording",
      INTERPRET: "Real estate explainer",
    },
    desc: {
      REPHRASE: "We turn what you want to say into real estate terms",
      INTERPRET: "We explain hard real estate messages in plain words",
    },
    modeLabel: "What do you need?",
    mode: {
      REPHRASE: "Use real estate terms",
      INTERPRET: "Explain real estate terms",
    },
    inputLabel: {
      REPHRASE: "What you, the tenant, want to say",
      INTERPRET: "Message from your agent or landlord",
    },
    placeholder: {
      REPHRASE: "e.g. I want to move out when the contract ends and get my deposit back safely",
      INTERPRET: "e.g. Please restore the property to its original condition by the expiry date",
    },
    count: "{{length}} / {{max}} characters",
    submit: {
      REPHRASE: "Convert",
      INTERPRET: "Explain",
    },
    resultTitle: {
      REPHRASE: "In real estate terms",
      INTERPRET: "In plain words",
    },
    example: {
      REPHRASE: {
        in: "I want to move out when the contract ends and get my deposit back safely.",
        out: "Notice of refusal to renew the lease upon expiry, and request for return of the lease deposit",
      },
      INTERPRET: {
        in: "We notify you of our refusal to renew the lease at its expiry. Please restore the property to its original condition by the expiry date and discuss the move-out schedule.",
        out: "They will not extend the contract and want you to move out. When you leave, return the home as it was at first (restoration), and agree on the move-out date together (handover).",
      },
    },
    rephraseKorean: "This is for your landlord or agent, so it will be written in Korean.",
    disclaimer: "For reference only. It has no legal effect",
    copy: "Copy",
    copied: "Copied",
    copyManually: "Could not copy automatically. Press and hold the text to copy it.",
    remaining: "{{count}} left today",
    privacy:
      "Your text is sent to Google's AI (Gemini) to get an answer. Names, phone numbers and account numbers are hidden and nothing is saved, but do not enter personal details such as ID numbers.",
    tooLong: "You can write up to 200 characters. Please shorten it.",
    empty: "Please enter some text",
    error: {
      RATE_LIMITED: "You have used all 10 tries for today. You can use it again after midnight.",
      AI_QUOTA_EXCEEDED: "Today's limit has been reached. Please try again tomorrow.",
      failed: "We could not get an answer. Please try again in a moment.",
    },
    signedOut: {
      title: "Sign in to use this",
      desc: "Each person can use AI 10 times a day, so you need to sign in.",
      exampleLabel: "How it helps",
      login: "Sign in",
    },
    loadError: "Could not load how many tries are left",
  },
} satisfies Resource;

export default en;

// docs/API.md 의 요청·응답 타입. 명세서가 바뀌면 이 파일을 같이 고친다.
// 이름 규칙: <Name>Response / <Name>Request (API.md 10장). 금액은 원 단위 number, 날짜는 "2026-11-06" 문자열.

// ---- 공통 값 (3·4장) ----

export type Phase = "BEFORE" | "DURING" | "AFTER";
export type HouseType = "VILLA" | "OFFICETEL" | "APARTMENT" | "HOUSE";
export type LeaseType = "JEONSE" | "MONTHLY";
export type Language = "ko" | "en" | "zh" | "vi" | "ja";

/** "YYYY-MM-DD" */
export type IsoDate = string;
/** "2026-11-06T09:30:00+09:00" */
export type IsoDateTime = string;
/** "09:30" */
export type IsoTime = string;

/** 특이사항 없음(회색) · 확인 필요(amber) · 특약 위반(coral). SAFE · DANGER 는 없다 */
export type CheckResult = "NO_ISSUE" | "NEEDS_CHECK" | "VIOLATION";
export type TaskStatus = "TODO" | "DONE" | "SKIPPED";
export type EventSource = "CONTRACT" | "USER" | "EXTRACTED";
export type EventType =
  | "CONTRACT"
  | "DOWN_PAYMENT"
  | "INTERIM_PAYMENT"
  | "BALANCE"
  | "MOVE_IN"
  | "MOVE_IN_REPORT"
  | "BROKER_FEE"
  | "LEASE_END"
  | "OTHER";
export type RegistryCheckPurpose = "BEFORE_CONTRACT" | "BEFORE_BALANCE" | "AFTER_MOVE_IN";
export type DefaulterMatch = "MATCHED" | "NOT_MATCHED" | "UNAVAILABLE";
export type OwnerNameMatch = "MATCHED" | "NOT_MATCHED" | "NOT_PROVIDED" | "NO_REGISTRY";
export type FlagCode = "LEGAL_DEADLINE_EXCEEDED" | "DATE_ORDER" | "PAST_DATE";
export type Flag = { code: FlagCode };

/** 5장 할 일 코드 */
export type TaskCode =
  | "REGISTRY_BEFORE_CONTRACT"
  | "DEPOSIT_RATIO"
  | "RENT_CONVERSION"
  | "DEFAULTER_LIST"
  | "LANDLORD_TAX"
  | "LANDLORD_IDENTITY"
  | "PROXY_CHECK"
  | "AGENT_LICENSE"
  | "CONTRACT_LEDGER_MATCH"
  | "STANDARD_CLAUSE"
  | "REGISTRY_BEFORE_BALANCE"
  | "MOVE_IN_REPORT"
  | "LEASE_REPORT"
  | "REGISTRY_AFTER_MOVE_IN"
  | "DEPOSIT_GUARANTEE"
  | "RESIDENCE_CHANGE_REPORT";

// ---- 실패 응답 (2-3, 11장) ----

export type ErrorCode =
  | "VALIDATION_FAILED"
  | "TEXT_TOO_LONG"
  | "REGISTRY_NOT_PDF"
  | "FILE_TOO_LARGE"
  | "AUTH_REQUIRED"
  | "SCHEDULE_CHANGED"
  | "FORBIDDEN"
  | "NOT_FOUND"
  | "JOB_NOT_FOUND"
  | "RATE_LIMITED"
  | "AI_QUOTA_EXCEEDED"
  | "EXTERNAL_API_FAILED"
  | "EXTERNAL_API_TIMEOUT"
  | "LLM_FAILED"
  | "INTERNAL_ERROR";

/** job `error.code` 로만 오는 코드 */
export type JobErrorCode =
  | "REGISTRY_NOT_REGISTRY"
  | "REGISTRY_NO_TEXT"
  | "REGISTRY_PARSE_FAILED"
  | "EXTRACTION_FAILED"
  | "CLAUSE_CHECK_FAILED";

export type FieldErrorReason = "REQUIRED" | "INVALID_FORMAT" | "OUT_OF_RANGE" | "TOO_LONG";
export type FieldErrorDto = { field: string; reason: FieldErrorReason };

export type ProblemResponse = {
  type: string;
  title: string;
  status: number;
  detail: string;
  instance: string;
  code: ErrorCode;
  errors: FieldErrorDto[];
};

// ---- job (2-4) ----

export type JobType = "REGISTRY_CHECK" | "SCHEDULE_EXTRACTION" | "CLAUSE_CHECK";
export type JobStatus = "PENDING" | "RUNNING" | "DONE" | "FAILED";
export type JobStep = { code: string; status: JobStatus };

export type JobAcceptedResponse = { jobId: string; status: JobStatus };

export type JobResponse<R = unknown> = {
  jobId: string;
  type: JobType;
  status: JobStatus;
  steps: JobStep[];
  resultId: number | null;
  result: R | null;
  error: { code: JobErrorCode } | null;
};

// ---- 로그인 · 내 정보 (8-1) ----

export type MeResponse = {
  id: number;
  nickname: string;
  isForeigner: boolean;
  language: Language;
  notificationEnabled: boolean;
  onboardedAt: IsoDateTime | null;
  createdAt: IsoDateTime;
};

export type DevLoginRequest = { nickname: string };

/** 보낸 키만 바뀐다. null 은 허용 안 함 */
export type UpdateMeRequest = Partial<
  Pick<MeResponse, "nickname" | "isForeigner" | "language" | "notificationEnabled">
>;

// ---- 주소 검색 (8-2) ----

export type AddressItem = {
  roadAddress: string;
  jibunAddress: string;
  zipCode: string;
  buildingName: string | null;
  admCd: string;
  sigunguCd: string;
  bjdongCd: string;
  isMountain: boolean;
  mainNo: string;
  subNo: string;
  pnu: string | null;
  lawdCd: string;
  /** 도로명주소 "공동주택" 여부라 연립·다세대도 true. 아파트 판단은 houseType 으로 */
  isMultiUnitHousing: boolean;
};

export type AddressSearchResponse = { totalCount: number; items: AddressItem[] };

// ---- 내 계약 (8-3) ----

export type ContractAddress = {
  roadAddress: string;
  jibunAddress: string;
  dong: string | null;
  ho: string | null;
  admCd: string;
  pnu: string | null;
};

export type ContractResponse = {
  houseType: HouseType | null;
  leaseType: LeaseType | null;
  deposit: number | null;
  monthlyRent: number | null;
  address: ContractAddress | null;
  contractDate: IsoDate | null;
  downPaymentDate: IsoDate | null;
  interimPaymentDate: IsoDate | null;
  balanceDate: IsoDate | null;
  moveInDate: IsoDate | null;
  moveInReportDate: IsoDate | null;
  brokerFeeDate: IsoDate | null;
  leaseEndDate: IsoDate | null;
  currentPhase: Phase;
  updatedAt: IsoDateTime | null;
};

/**
 * 보낸 키만 바뀌고 null 은 지운다. address 는 통째로 바뀐다.
 * 일정 날짜는 수동 일정 PUT, 신고일은 할 일 완료가 맡아서 여기 없다 (내계약_API.md 키 소유)
 */
export type UpdateContractRequest = Partial<
  Pick<
    ContractResponse,
    | "houseType"
    | "leaseType"
    | "deposit"
    | "monthlyRent"
    | "moveInDate"
    | "leaseEndDate"
    | "address"
  >
>;

// ---- 타임라인 (8-4) ----

export type TimelineTask = {
  taskCode: TaskCode;
  order: number;
  status: TaskStatus;
  isApplicable: boolean;
  dueDate: IsoDate | null;
  /** dueDate − today. 3 → "D-3", 0 → "D-Day", -2 → "D+2" */
  dDay: number | null;
  /** 법정 기한 */
  deadline: IsoDate | null;
  /** 신고한 다음 날 0시. 전입신고 · 체류지 변경신고만 */
  effectiveAt: IsoDateTime | null;
  registryCheckId: number | null;
};

export type TimelineEvent = {
  /** "CONTRACT:BALANCE" 또는 "EVENT:31" */
  id: string;
  eventType: EventType;
  source: EventSource;
  /** null 이면 eventType 으로 이름 표시 */
  title: string | null;
  date: IsoDate;
  time: IsoTime | null;
  dDay: number | null;
  flag: Flag | null;
};

export type TimelineResponse = {
  contract: { date: IsoDate | null; dDay: number | null };
  balance: { date: IsoDate | null; dDay: number | null };
  today: IsoDate;
  currentPhase: Phase;
  phase: Phase;
  doneCount: number;
  totalCount: number;
  nextTask: { taskCode: TaskCode; phase: Phase; dDay: number | null } | null;
  tasks: TimelineTask[];
  events: TimelineEvent[];
};

export type UpdateTaskStatusRequest = { status: TaskStatus; doneDate?: IsoDate };
export type TaskStatusResponse = { taskCode: TaskCode; status: TaskStatus; updatedAt: IsoDateTime };

export type SyncTasksRequest = {
  statuses: { taskCode: TaskCode; status: TaskStatus; updatedAt: IsoDateTime }[];
};

export type EventRequest = { title: string; date: IsoDate; time: IsoTime | null };
export type EventResponse = TimelineEvent;

// ---- 카톡 일정 추출 (8-5) ----

export type ScheduleExtractionRequest = { text: string };

export type ScheduleCandidate = {
  tempId: string;
  eventType: EventType;
  title: string | null;
  date: IsoDate;
  time: IsoTime | null;
  flag: Flag | null;
};

/** job result */
export type ScheduleExtractionResult = { isEmpty: boolean; candidates: ScheduleCandidate[] };

export type ScheduleConfirmRequest = { items: Omit<ScheduleCandidate, "flag">[] };

// ---- 계약 중 외부 조회 (8-6) ----

export type BusinessStatus = "ACTIVE" | "SUSPENDED" | "CLOSED" | "NOT_REGISTERED";
export type BusinessStatusRequest = { businessNumber: string };
export type BusinessStatusResponse = {
  businessNumber: string;
  status: BusinessStatus;
  closedDate: IsoDate | null;
  checkedAt: IsoDateTime;
};

export type BuildingLedgerResponse = {
  unitMatchStatus: "MATCHED" | "NOT_FOUND" | "AMBIGUOUS" | "NOT_REQUESTED" | "INCOMPLETE";
  checkedAt: IsoDateTime;
  buildingName: string | null;
  mainPurpose: string | null;
  detailPurpose: string | null;
  approvalDate: IsoDate | null;
  unit: { dong: string; ho: string; exclusiveArea: number; purpose: string } | null;
  isUnitFound: boolean;
};

export type StandardClause = {
  clauseCode: string;
  order: number;
  originalText: string;
  source: string;
  sourceUrl: string;
};

export type ClauseCheckRequest = { contractClauseText: string };
export type ClauseCheckStatus = "INCLUDED" | "MISSING" | "UNCLEAR";
/** job result */
export type ClauseCheckResult = {
  items: { clauseCode: string; status: ClauseCheckStatus }[];
  requestMessage: string;
};

// ---- 등기부 (8-7) ----

export type RestrictionType =
  "SEIZURE" | "PROVISIONAL_SEIZURE" | "AUCTION" | "LEASEHOLD_REGISTRATION";

export type RegistryMortgageItem = {
  rankNo: string;
  receiptDate: IsoDate;
  receiptNo: string;
  /** 못 읽으면 null (합계에서 빠짐) */
  maxClaimAmount: number | null;
  isNew: boolean;
};

export type RegistryRestrictionItem = {
  type: RestrictionType;
  /** 순위번호가 갑구·을구에서 겹친다 (예: 갑7 압류, 을7 임차권) */
  section: "GAP" | "EUL";
  rankNo: string;
  receiptDate: IsoDate;
  receiptNo: string;
  isNew: boolean;
};

export type RegistryCheckResponse = {
  id: number | null;
  purpose: RegistryCheckPurpose;
  issuedAt: IsoDateTime;
  isStale: boolean;
  pendingApplication: boolean;
  base: { id: number; purpose: RegistryCheckPurpose; issuedAt: IsoDateTime } | null;
  summary: { needsCheckCount: number; violationCount: number };
  address: { result: CheckResult; isMatched: boolean };
  ownership: {
    result: CheckResult;
    ownerNameMatch: OwnerNameMatch;
    hasTrust: boolean;
    isOwnerChanged: boolean | null;
  };
  mortgage: {
    result: CheckResult;
    count: number;
    maxClaimTotal: number;
    newCount: number;
    /** 요약 페이지와 본문 목록이 달라 합집합을 보여 줌 */
    isSourceMismatch: boolean;
    items: RegistryMortgageItem[];
  };
  restriction: {
    result: CheckResult;
    newCount: number;
    isSourceMismatch: boolean;
    items: RegistryRestrictionItem[];
  };
  createdAt: IsoDateTime | null;
};

export type OwnerMatchRequest = { name: string };
export type OwnerMatchResponse = {
  ownerNameMatch: OwnerNameMatch;
  registryCheckId: number | null;
  issuedAt: IsoDateTime | null;
};

// ---- 상습 채무불이행자 명단 (8-8) ----

export type DefaulterItem = {
  name: string;
  isCorporation: boolean;
  age: number | null;
  region: string | null;
};

export type DefaulterResponse = {
  match: DefaulterMatch;
  baseDate: IsoDate | null;
  checkedAt: IsoDateTime;
  items: DefaulterItem[];
};

// ---- 공시가격 · 실거래가 (8-9) ----

/** 오피스텔은 국세청 기준시가 파일을 DB에 적재해 조회한다. AMBIGUOUS 는 오피스텔 후보 선택 필요 */
export type OfficialPriceStatus = "FOUND" | "NOT_FOUND" | "UNAVAILABLE" | "AMBIGUOUS";

/** 화면 이름을 가른다: 공동주택가격(빌라·아파트) / 국세청 기준시가(오피스텔) */
export type OfficialPriceType = "PUBLIC_HOUSING_PRICE" | "NTS_STANDARD_PRICE";

/** 파일의 한 행. 고르면 unitId 를 그대로 다시 보낸다 */
export type OfficetelCandidate = {
  unitId: string;
  buildingName: string;
  /** 지하층은 음수. 파일 층이 숫자가 아니면 null */
  floor: number | null;
  ho: string;
  exclusiveArea: number;
  sharedArea: number | null;
  officialPrice: number | null;
};

export type HousingPriceQuery = {
  houseType: Exclude<HouseType, "HOUSE">;
  pnu: string;
  lawdCd: string;
  jibunAddress: string;
  /** 동이 없는 건물은 보내지 않는다. "가" · "B" 처럼 숫자가 아닌 값도 있다 */
  dong?: string;
  /** 숫자만. 오피스텔은 "A-101" 처럼 글자도 있다 */
  ho: string;
  deposit: number;
  exclusiveArea?: number;
  /** 오피스텔: 지번으로 못 찾았을 때 후보를 찾는 데 쓴다 */
  buildingName?: string;
  /** 오피스텔: candidates 에서 사용자가 고른 값 */
  unitId?: string;
};

export type HousingPriceResponse = {
  houseType: HouseType;
  deposit: number;
  officialPrice: number | null;
  officialPriceStatus: OfficialPriceStatus;
  officialPriceType: OfficialPriceType;
  candidates: OfficetelCandidate[];
  baseYear: number | null;
  depositRatio: number | null;
  trades: {
    from: string;
    to: string;
    /** 층 · 면적은 원본에서 못 읽으면 null (API.md 8-9) */
    items: {
      dealDate: IsoDate;
      floor: number | null;
      dealAmount: number;
      exclusiveArea: number | null;
    }[];
  };
};

// ---- 쉬운 말 (8-10) ----

export type EasyTextMode = "INTERPRET" | "REPHRASE";
/** language: 풀어 쓴 결과의 언어(INTERPRET 만). 없으면 ko. REPHRASE 결과는 언제나 한국어 */
export type EasyTextRequest = { mode: EasyTextMode; text: string; language?: Language };
export type EasyTextResponse = { mode: EasyTextMode; result: string; remainingToday: number };
export type EasyTextUsageResponse = { dailyLimit: number; remainingToday: number };

// ---- 알림 · 시연 (8-11) ----

export type PushSubscriptionRequest = { endpoint: string; keys: { p256dh: string; auth: string } };
export type DemoClockRequest = { now: IsoDateTime };

// ---- 개발용 ----

export type HealthResponse = {
  status: "UP" | "DOWN";
  time: IsoDateTime;
  database: "connected" | "unreachable";
  migration: "applied" | "unknown";
};

/** 수동일정_API 부록: 전체 편집 스냅샷. 기존 GET /timeline과 구분한다. */
export type ManualScheduleRequest = {
  revision: number;
  downPaymentDate: IsoDate | null;
  downPaymentTime: IsoTime | null;
  balanceDate: IsoDate | null;
  brokerFeeDate: IsoDate | null;
  registryCheckDate: IsoDate | null;
  extras: {
    id: string;
    kind: "MOVE_IN" | "MOVE_IN_REPORT" | "FIXED_DATE" | "INTERIM_PAYMENT" | "CUSTOM";
    title: string;
    date: IsoDate;
    time: IsoTime | null;
  }[];
};
export type ManualScheduleResponse = ManualScheduleRequest & {
  today: IsoDate;
  updatedAt: IsoDateTime | null;
  contract: { date: IsoDate | null; dDay: number | null };
  balance: { date: IsoDate | null; dDay: number | null };
  events: TimelineEvent[];
};

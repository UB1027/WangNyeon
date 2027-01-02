// 서버 DTO와 같은 모양. 바꾸면 Java 쪽 record도 같이 본다.
// 날짜(LocalDate)는 Jackson 기본 설정대로 "2003-04-01" 문자열로 온다.

/** com.wangnyeon.domain.recommendations.dto.MatchStatus */
export type MatchStatus = 'SAME_STORE' | 'DIFFERENT_STORE' | 'NO_RECORD' | 'AMBIGUOUS' | 'UNMATCHED';

/** 자리를 정한 추천. 이 상태만 그 시절 가게와 공유 문장이 있다. */
export type LocatedStatus = Extract<MatchStatus, 'SAME_STORE' | 'DIFFERENT_STORE' | 'NO_RECORD'>;

/** StoreResponse. address는 도로명 주소가 있으면 도로명, 없으면 지번이다. */
export interface Store {
    name: string;
    address: string;
    openedOn: string;
    closedOn: string | null;
}

/** RecommendationSummaryResponse */
export interface Recommendation {
    id: string;
    name: string;
    mentionCount: number;
    averageRank: number;
    status: MatchStatus;
    placeId: number | null;
    currentStore: Store | null;
    thenStores: Store[];
    message: string | null;
}

/** 자리를 정한 추천. 서버는 이때 placeId, currentStore, message를 늘 채운다. */
export interface LocatedRecommendation extends Recommendation {
    status: LocatedStatus;
    placeId: number;
    currentStore: Store;
    message: string;
}

/** RecommendationListResponse */
export interface RecommendationList {
    year: number;
    measuredWeek: string | null;
    modelCount: number;
    recommendations: Recommendation[];
}

/** TimelineStoreResponse */
export interface TimelineStore {
    name: string;
    openedOn: string;
    closedOn: string | null;
}

/** PlaceTimelineResponse. lotAddress(지번)에는 늘 동 이름이 들어 있다. */
export interface PlaceTimeline {
    placeId: number;
    roadAddress: string | null;
    lotAddress: string;
    stores: TimelineStore[];
}

/** ShareCreateResponse */
export interface ShareCreated {
    shareId: string;
}

/** ApiExceptionHandler가 주는 ProblemDetail */
export interface Problem {
    status: number;
    detail: string;
    code: string;
}

/** static/data/may-sites.json 한 줄 */
export interface MaySite {
    no: number;
    name: string;
    description: string;
    /** 지번 주소에 들어가는 "구 동" 이름. 가게 지번 주소가 이 중 하나를 품으면 같은 동으로 본다. */
    districts: string[];
    /** 추모 공간. 근처 가게를 붙이지 않는다. */
    memorial?: boolean;
}

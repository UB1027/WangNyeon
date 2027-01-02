// 화면에 보일 문구와 숫자를 만드는 순수 함수들. DOM을 모르므로 node --test로 바로 검사한다.
import type { LocatedRecommendation, MaySite, Recommendation, Store, TimelineStore } from './types.ts';

export type ThenKind = 'diff' | 'same' | 'none';

export interface ThenSummary {
    kind: ThenKind;
    /** 작은 글씨: "2009년엔 이 자리에" */
    label: string;
    /** 큰 글씨: "충장다방" */
    value: string;
}

const MAX_NAMED_STORES = 2;

export function isLocated(recommendation: Recommendation): recommendation is LocatedRecommendation {
    return recommendation.status === 'SAME_STORE'
        || recommendation.status === 'DIFFERENT_STORE'
        || recommendation.status === 'NO_RECORD';
}

/** 서버 ShareMessage와 같은 규칙: 그해 가게가 여럿이면 두 곳까지 이름을 쓰고 나머지는 "외 N곳". */
export function namedStores(stores: readonly Pick<Store, 'name'>[]): string {
    const names = stores.slice(0, MAX_NAMED_STORES).map((store) => store.name).join(', ');
    const rest = stores.length - MAX_NAMED_STORES;
    return rest > 0 ? `${names} 외 ${rest}곳` : names;
}

export function describeThen(recommendation: LocatedRecommendation, year: number): ThenSummary {
    switch (recommendation.status) {
        case 'SAME_STORE':
            return { kind: 'same', label: `${year}년에도`, value: '이 가게 그대로' };
        case 'DIFFERENT_STORE':
            return { kind: 'diff', label: `${year}년엔 이 자리에`, value: namedStores(recommendation.thenStores) };
        case 'NO_RECORD':
            return { kind: 'none', label: `${year}년엔`, value: '음식점 기록 없음' };
    }
}

/** 오월의 자리 목록처럼 좁은 곳에 한 줄로 쓰는 문구 */
export function describeThenShort(recommendation: LocatedRecommendation, year: number): string {
    const then = describeThen(recommendation, year);
    switch (then.kind) {
        case 'diff':
            return `${year}년엔 ${then.value}`;
        case 'same':
            return `${year}년에도 그대로`;
        case 'none':
            return `${year}년엔 기록 없음`;
    }
}

export function countKinds(recommendations: readonly LocatedRecommendation[], year: number): Record<ThenKind, number> {
    const counts: Record<ThenKind, number> = { diff: 0, same: 0, none: 0 };
    for (const recommendation of recommendations) {
        counts[describeThen(recommendation, year).kind]++;
    }
    return counts;
}

export function unlocatedReason(recommendation: Recommendation): string {
    return recommendation.status === 'AMBIGUOUS' ? '같은 이름 지점이 여러 곳' : '영업 중인 가게 중 이름이 맞는 곳 없음';
}

export function yearsAgoLabel(year: number, thisYear: number): string {
    const diff = thisYear - year;
    return diff <= 0 ? '올해' : `${diff}년 전`;
}

/** "2026-12-28" → "2026년 12월 28일" */
export function formatDate(isoDate: string): string {
    const [year, month, day] = isoDate.split('-').map(Number);
    return `${year}년 ${month}월 ${day}일`;
}

// 2026년 7월 1일부터 광주광역시 주소가 전남광주통합특별시로 바뀌었다. 데이터에는 두 표기가 섞여 있을 수 있다.
const PROVINCE_PREFIX = /^(광주광역시|광주시|광주|전남광주통합특별시|전남광주특별시)\s+/;

/** "광주광역시 동구 금남로 245" → "동구 금남로". 시·도 이름은 빼고 구와 그다음 한 칸만 남긴다. */
export function shortAddress(address: string): string {
    const words = address.trim().replace(PROVINCE_PREFIX, '').split(/\s+/);
    return words.slice(0, 2).join(' ');
}

// ---- 가게 변천사 막대 ----

export type TimelineRole = 'then' | 'now' | 'current' | 'past';

export interface TimelineRow {
    name: string;
    period: string;
    role: TimelineRole;
    /** 막대 시작 위치와 길이. 축 전체를 100으로 본 백분율이다. */
    left: number;
    width: number;
}

export interface TimelineChart {
    rows: TimelineRow[];
    /** 고른 해를 가리키는 세로선 위치 (백분율) */
    markLeft: number;
    axisStart: number;
    axisEnd: number;
}

const MIN_BAR_WIDTH = 1.5;

const round1 = (value: number): number => Math.round(value * 10) / 10;

function storeKey(store: Pick<TimelineStore, 'name' | 'openedOn'>): string {
    return `${store.name}\u0000${store.openedOn}`;
}

/** "2003-04-01" → 2003.25 처럼 연 단위 소수로 바꾼다. */
export function yearFraction(isoDate: string): number {
    const [year = 0, month = 1, day = 1] = isoDate.split('-').map(Number);
    const start = Date.UTC(year, 0, 1);
    const end = Date.UTC(year + 1, 0, 1);
    return year + (Date.UTC(year, month - 1, day) - start) / (end - start);
}

export function buildTimeline(
    stores: readonly TimelineStore[],
    recommendation: LocatedRecommendation,
    options: { year: number; minYear: number; today: string },
): TimelineChart {
    const thisYear = Number(options.today.slice(0, 4));
    const earliest = stores.reduce((min, store) => Math.min(min, Math.floor(yearFraction(store.openedOn))), options.minYear);
    const axisStart = Math.min(options.minYear, earliest);
    const axisEnd = thisYear + 1;
    const span = axisEnd - axisStart;
    const todayFraction = yearFraction(options.today);
    const percent = (value: number): number => round1(((value - axisStart) / span) * 100);

    const currentKey = storeKey(recommendation.currentStore);
    const thenKeys = new Set(recommendation.thenStores.map(storeKey));

    const rows = stores.map((store): TimelineRow => {
        const key = storeKey(store);
        const isCurrent = key === currentKey;
        // 주인이 바뀌어 다시 신고한 같은 이름 가게는 서버가 같은 가게로 본다. 색도 같게 칠한다.
        const isSameAsCurrent = isCurrent || store.name === recommendation.currentStore.name;
        let role: TimelineRole = 'past';
        if (thenKeys.has(key)) {
            role = isSameAsCurrent ? 'now' : 'then';
        } else if (isCurrent) {
            role = 'current';
        }
        const opened = yearFraction(store.openedOn);
        const closed = store.closedOn ? yearFraction(store.closedOn) : todayFraction;
        const left = Math.max(0, percent(opened));
        return {
            name: store.name,
            period: `${store.openedOn.slice(0, 4)} – ${store.closedOn ? store.closedOn.slice(0, 4) : '지금'}`,
            role,
            left,
            width: round1(Math.min(100 - left, Math.max(MIN_BAR_WIDTH, percent(closed) - left))),
        };
    });

    return { rows, markLeft: percent(options.year + 0.5), axisStart, axisEnd };
}

// ---- 오월의 자리 ----

export interface SiteView {
    site: MaySite;
    near: LocatedRecommendation[];
}

/**
 * 가게 지번 주소가 사적지의 "구 동"을 품으면 같은 동으로 본다. 좌표가 없어서 쓰는 근사다.
 * 띄어쓰기가 한 칸 이상이어도 맞도록 공백을 한 칸으로 줄여서 비교한다.
 */
export function matchSites(
    sites: readonly MaySite[],
    recommendations: readonly LocatedRecommendation[],
    lotAddressOf: (placeId: number) => string | undefined,
): SiteView[] {
    const squash = (text: string): string => text.replace(/\s+/g, ' ').trim();
    return sites.map((site) => {
        if (site.memorial) {
            return { site, near: [] };
        }
        const districts = site.districts.map(squash);
        const near = recommendations.filter((recommendation) => {
            const lotAddress = lotAddressOf(recommendation.placeId);
            return lotAddress !== undefined && districts.some((district) => squash(lotAddress).includes(district));
        });
        return { site, near };
    });
}

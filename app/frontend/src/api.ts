import type { MaySite, PlaceTimeline, Problem, RecommendationList, ShareCreated } from './types.ts';

/** 서버가 ProblemDetail로 답한 실패. detail은 화면에 그대로 보여 줄 수 있는 문장이다. */
export class ApiError extends Error {
    readonly status: number;
    readonly code: string;

    constructor(status: number, code: string, detail: string) {
        super(detail);
        this.name = 'ApiError';
        this.status = status;
        this.code = code;
    }
}

const FALLBACK_DETAIL = '잠시 후 다시 시도해 주세요.';

function isProblem(value: unknown): value is Problem {
    return typeof value === 'object' && value !== null
        && typeof (value as Problem).detail === 'string'
        && typeof (value as Problem).code === 'string';
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
    const headers = new Headers(init.headers);
    headers.set('Accept', 'application/json');
    let response: Response;
    try {
        response = await fetch(path, { ...init, headers });
    } catch (error) {
        if (error instanceof DOMException && error.name === 'AbortError') {
            throw error;
        }
        throw new ApiError(0, 'NETWORK', '인터넷 연결을 확인해 주세요.');
    }
    if (response.ok) {
        return await response.json() as T;
    }
    const body: unknown = await response.json().catch(() => null);
    if (isProblem(body)) {
        throw new ApiError(response.status, body.code, body.detail);
    }
    throw new ApiError(response.status, 'UNKNOWN', FALLBACK_DETAIL);
}

export function fetchRecommendations(year: number, signal?: AbortSignal): Promise<RecommendationList> {
    const params = new URLSearchParams({ year: String(year) });
    return request(`/recommendations?${params}`, signal ? { signal } : {});
}

export function fetchTimeline(placeId: number): Promise<PlaceTimeline> {
    return request(`/places/${encodeURIComponent(String(placeId))}/timeline`);
}

export function createShare(recommendationId: string, year: number): Promise<ShareCreated> {
    return request('/shares', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ recommendationId, year }),
    });
}

export function fetchMaySites(url: string): Promise<MaySite[]> {
    return request(url);
}

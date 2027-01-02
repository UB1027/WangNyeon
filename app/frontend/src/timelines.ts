import { fetchTimeline } from './api.ts';
import type { PlaceTimeline } from './types.ts';

/**
 * 자리별 가게 변천사. 자리의 이력은 고른 해와 상관없으므로 한 번 받으면 페이지가 살아 있는 동안 다시 쓴다.
 * 실패한 요청은 지워서 다음에 다시 시도할 수 있게 한다.
 */
export class TimelineCache {
    private readonly pending = new Map<number, Promise<PlaceTimeline>>();
    private readonly loaded = new Map<number, PlaceTimeline>();

    get(placeId: number): Promise<PlaceTimeline> {
        let request = this.pending.get(placeId);
        if (!request) {
            request = fetchTimeline(placeId).then(
                (timeline) => {
                    this.loaded.set(placeId, timeline);
                    return timeline;
                },
                (error: unknown) => {
                    this.pending.delete(placeId);
                    throw error;
                },
            );
            this.pending.set(placeId, request);
        }
        return request;
    }

    /** 이미 받아 둔 것만 돌려준다. 요청은 하지 않는다. */
    peek(placeId: number): PlaceTimeline | undefined {
        return this.loaded.get(placeId);
    }
}

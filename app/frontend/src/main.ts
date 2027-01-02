import { fetchMaySites, fetchRecommendations } from './api.ts';
import { isLocated, matchSites } from './format.ts';
import { MayView } from './may.ts';
import { PicksView } from './picks.ts';
import { TimelineCache } from './timelines.ts';
import type { LocatedRecommendation, MaySite, RecommendationList } from './types.ts';
import { YearPicker } from './year-picker.ts';

const DEBOUNCE_MS = 300;

interface PageConfig {
    minYear: number;
    maxYear: number;
    initialYear: number;
    maySitesUrl: string;
    /** 공유 링크(/s/{id})로 열었는지. 그때는 주소창을 건드리지 않는다. */
    fromShare: boolean;
}

function readConfig(): PageConfig {
    const data = document.body.dataset;
    const number = (key: string): number => {
        const value = Number(data[key]);
        if (!Number.isInteger(value)) {
            throw new Error(`body의 data-${key} 값이 없습니다. PageController가 모델에 넣는지 확인해 주세요.`);
        }
        return value;
    };
    return {
        minYear: number('minYear'),
        maxYear: number('maxYear'),
        initialYear: number('initialYear'),
        maySitesUrl: data['maySitesUrl'] ?? '/data/may-sites.json',
        fromShare: document.getElementById('share-banner') !== null,
    };
}

/** 브라우저 시간대 기준 오늘 (YYYY-MM-DD). 막대 끝을 정하는 데만 쓴다. */
function todayIso(): string {
    const now = new Date();
    const pad = (value: number): string => String(value).padStart(2, '0');
    return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
}

function start(): void {
    const config = readConfig();
    const timelines = new TimelineCache();
    const may = new MayView();

    let sites: MaySite[] | null = null;
    let shown: RecommendationList | null = null;

    const locatedOf = (list: RecommendationList): LocatedRecommendation[] => list.recommendations.filter(isLocated);
    const siteViews = (list: RecommendationList) =>
        matchSites(sites ?? [], locatedOf(list), (placeId) => timelines.peek(placeId)?.lotAddress);

    const picks = new PicksView({
        timelines,
        minYear: config.minYear,
        today: todayIso(),
        maySiteOf: (recommendation) => shown && sites
            ? siteViews(shown).find((view) => view.near.includes(recommendation))?.site.name
            : undefined,
    });

    // 같은 해를 다시 고르면 받아 둔 결과를 쓴다. 실패한 해는 지워서 다시 시도할 수 있게 한다.
    const cache = new Map<number, Promise<RecommendationList>>();
    const load = (year: number): Promise<RecommendationList> => {
        let request = cache.get(year);
        if (!request) {
            request = fetchRecommendations(year);
            request.catch(() => cache.delete(year));
            cache.set(year, request);
        }
        return request;
    };

    // 사적지 곁 판정에는 가게 지번 주소가 필요하다. 자리 이력은 해와 상관없으니 한 번씩만 받는다.
    const locate = async (list: RecommendationList): Promise<void> => {
        if (!sites) {
            return;
        }
        may.render(siteViews(list), list.year, true);
        await Promise.allSettled(locatedOf(list).map((recommendation) => timelines.get(recommendation.placeId)));
        if (shown === list) {
            may.render(siteViews(list), list.year, false);
            picks.refreshMayTags();
        }
    };

    let latest = 0;
    const show = async (year: number): Promise<void> => {
        const ticket = ++latest;
        picks.showLoading();
        try {
            const list = await load(year);
            if (ticket !== latest) {
                return; // 그사이 다른 해를 골랐다.
            }
            shown = list;
            picks.render(list);
            void locate(list);
        } catch (error) {
            if (ticket === latest) {
                picks.showError(error, () => void show(year));
            }
        }
    };

    const picker = new YearPicker({
        min: config.minYear,
        max: config.maxYear,
        initial: config.initialYear,
        debounceMs: DEBOUNCE_MS,
        onSettle: (year) => {
            if (!config.fromShare) {
                history.replaceState(null, '', `/?year=${year}`);
            }
            void show(year);
        },
    });

    document.getElementById('share-close')?.addEventListener('click', () => {
        document.getElementById('share-banner')?.remove();
        config.fromShare = false;
        history.replaceState(null, '', `/?year=${picker.current}`);
    });

    may.showLoading();
    fetchMaySites(config.maySitesUrl).then(
        (loaded) => {
            sites = loaded;
            if (shown) {
                void locate(shown);
            }
        },
        () => may.showError(),
    );

    void show(picker.current);
}

start();

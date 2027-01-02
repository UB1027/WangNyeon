import { ApiError, createShare } from './api.ts';
import { copyText, shareLink } from './clipboard.ts';
import { byId, CHEVRON_DOWN, h, icon } from './dom.ts';
import {
    buildTimeline, countKinds, describeThen, formatDate, isLocated, shortAddress, unlocatedReason,
} from './format.ts';
import type { TimelineCache } from './timelines.ts';
import type { LocatedRecommendation, PlaceTimeline, RecommendationList } from './types.ts';

const FEEDBACK_MS = 2000;

export interface PicksOptions {
    timelines: TimelineCache;
    minYear: number;
    today: string;
    /** 사적지와 같은 동이면 사적지 이름. 아직 모르면 undefined. */
    maySiteOf: (recommendation: LocatedRecommendation) => string | undefined;
}

export class PicksView {
    private readonly list = byId('picks-list', HTMLOListElement);
    private readonly status = byId('picks-status', HTMLDivElement);
    private readonly meta = byId('picks-meta', HTMLParagraphElement);
    private readonly counts = byId('picks-counts', HTMLElement);
    private readonly unlocated = byId('picks-unlocated', HTMLParagraphElement);
    private readonly countDiff = byId('count-diff', HTMLElement);
    private readonly countSame = byId('count-same', HTMLElement);
    private readonly countNone = byId('count-none', HTMLElement);

    /** 펼쳐 둔 추천. 해를 바꿔도 같은 추천이 목록에 있으면 그대로 펼쳐 둔다. */
    private openId: string | null = null;
    private firstRender = true;
    private current: { data: RecommendationList; located: LocatedRecommendation[] } | null = null;

    private readonly options: PicksOptions;

    constructor(options: PicksOptions) {
        this.options = options;
    }

    showLoading(): void {
        this.status.replaceChildren(
            h('span', { class: 'skeleton', style: 'width: 55%' }),
            h('span', { class: 'skeleton', style: 'width: 80%' }),
            h('span', { class: 'skeleton', style: 'width: 40%' }),
            h('span', { class: 'muted' }, '그해 가게 기록을 찾고 있어요.'),
        );
        this.status.setAttribute('aria-busy', 'true');
        this.list.setAttribute('aria-busy', 'true');
    }

    showError(error: unknown, retry: () => void): void {
        const message = error instanceof ApiError ? error.message : '잠시 후 다시 시도해 주세요.';
        const button = h('button', { class: 'btn btn--ghost', type: 'button' }, '다시 시도');
        button.addEventListener('click', retry);
        this.status.replaceChildren(h('strong', {}, message), button);
        this.status.removeAttribute('aria-busy');
        this.list.removeAttribute('aria-busy');
        this.list.replaceChildren();
        this.counts.hidden = true;
        this.unlocated.hidden = true;
    }

    render(data: RecommendationList): void {
        const located = data.recommendations.filter(isLocated);
        const skipped = data.recommendations.filter((recommendation) => !isLocated(recommendation));
        this.current = { data, located };

        this.status.replaceChildren();
        this.status.removeAttribute('aria-busy');
        this.list.removeAttribute('aria-busy');

        const week = data.measuredWeek ? `${formatDate(data.measuredWeek)} 주 측정` : '측정 주 정보 없음';
        this.meta.textContent = `AI ${data.modelCount}개 모델 종합 · ${week}`;

        const counts = countKinds(located, data.year);
        this.countDiff.textContent = String(counts.diff);
        this.countSame.textContent = String(counts.same);
        this.countNone.textContent = String(counts.none);
        this.counts.hidden = located.length === 0;

        if (this.firstRender) {
            this.openId = located[0]?.id ?? null;
            this.firstRender = false;
        }
        if (located.length === 0) {
            this.status.replaceChildren(h('strong', {}, '이번 주 AI 추천 중 자리를 찾은 가게가 없어요.'));
        }
        this.list.replaceChildren(...located.map((recommendation, index) => this.renderItem(recommendation, index, data)));

        this.unlocated.hidden = skipped.length === 0;
        this.unlocated.textContent = skipped.length === 0 ? '' : `자리를 정하지 못한 추천 ${skipped.length}곳은 뺐어요. `
            + skipped.map((recommendation) => `${recommendation.name}(${unlocatedReason(recommendation)})`).join(', ');
    }

    /** 사적지 판정이 끝나면 표시만 다시 그린다. */
    refreshMayTags(): void {
        if (this.current) {
            this.render(this.current.data);
        }
    }

    private renderItem(recommendation: LocatedRecommendation, index: number, data: RecommendationList): HTMLLIElement {
        const then = describeThen(recommendation, data.year);
        const panelId = `pick-panel-${index}`;
        const isOpen = this.openId === recommendation.id;
        const maySite = this.options.maySiteOf(recommendation);

        const head = h('button', {
            class: 'pick__head', type: 'button', 'aria-expanded': String(isOpen), 'aria-controls': panelId,
        },
            h('span', { class: 'pick__rank' }, index + 1),
            h('span', { class: 'pick__main' },
                h('span', { class: 'pick__name' }, recommendation.name),
                h('span', { class: 'pick__meta' },
                    `${shortAddress(recommendation.currentStore.address)} · AI ${recommendation.mentionCount}/${data.modelCount}`,
                    maySite !== undefined && h('span', { class: 'tag-may' }, `5·18 사적지 곁 · ${maySite}`),
                ),
            ),
            h('span', { class: 'pick__then' },
                h('span', { class: 'pick__then-label' }, then.label),
                h('span', { class: `pick__then-value pick__then-value--${then.kind}` }, then.value),
            ),
            icon(CHEVRON_DOWN, 'pick__chevron'),
        );

        const panel = h('div', { class: 'pick__panel', id: panelId, hidden: !isOpen });
        if (isOpen) {
            this.fillPanel(panel, recommendation, data.year);
        }

        head.addEventListener('click', () => {
            const opening = head.getAttribute('aria-expanded') !== 'true';
            // 한 번에 하나만 펼친다. 다른 줄은 접는다.
            for (const other of this.list.querySelectorAll<HTMLButtonElement>('.pick__head[aria-expanded="true"]')) {
                other.setAttribute('aria-expanded', 'false');
                const otherPanel = document.getElementById(other.getAttribute('aria-controls') ?? '');
                if (otherPanel) {
                    otherPanel.hidden = true;
                }
            }
            this.openId = opening ? recommendation.id : null;
            head.setAttribute('aria-expanded', String(opening));
            panel.hidden = !opening;
            if (opening && panel.childElementCount === 0) {
                this.fillPanel(panel, recommendation, data.year);
            }
        });

        return h('li', { class: 'pick' }, head, panel);
    }

    private fillPanel(panel: HTMLDivElement, recommendation: LocatedRecommendation, year: number): void {
        const feedback = h('span', { class: 'feedback', role: 'status' });
        const copyButton = h('button', { class: 'btn btn--primary', type: 'button' }, '문장 복사');
        const shareButton = h('button', { class: 'btn btn--ghost', type: 'button' }, '링크로 보내기');

        copyButton.addEventListener('click', async () => {
            const ok = await copyText(recommendation.message);
            flash(copyButton, ok ? '복사했어요' : '문장 복사', feedback, ok ? '' : '복사하지 못했어요. 문장을 길게 눌러 복사해 주세요.');
        });

        shareButton.addEventListener('click', async () => {
            shareButton.disabled = true;
            try {
                const { shareId } = await createShare(recommendation.id, year);
                const url = new URL(`/s/${encodeURIComponent(shareId)}`, location.origin).toString();
                const outcome = await shareLink({ title: '왕년', text: recommendation.message, url });
                const messages = { shared: '', cancelled: '', copied: '링크를 복사했어요.', failed: `이 링크를 보내 주세요: ${url}` };
                feedback.textContent = messages[outcome];
            } catch (error) {
                feedback.textContent = error instanceof ApiError ? error.message : '링크를 만들지 못했어요.';
            } finally {
                shareButton.disabled = false;
            }
        });

        const timeline = h('ol', { class: 'timeline', 'aria-busy': 'true' },
            h('li', { class: 'muted small' }, '이 자리의 기록을 불러오고 있어요.'));

        panel.replaceChildren(
            h('div', { class: 'pick__panel-col' },
                h('span', { class: 'panel-label' }, '단톡방에 보낼 문장'),
                h('p', { class: 'bubble' }, recommendation.message),
                h('div', { class: 'actions' }, copyButton, shareButton),
                feedback,
            ),
            h('div', { class: 'pick__panel-col' },
                h('span', { class: 'panel-label' }, '이 자리를 거쳐 간 가게'),
                timeline,
            ),
        );

        this.options.timelines.get(recommendation.placeId).then(
            (place) => this.fillTimeline(timeline, place, recommendation, year),
            () => {
                timeline.removeAttribute('aria-busy');
                timeline.replaceChildren(h('li', { class: 'muted small' }, '이 자리의 기록을 불러오지 못했어요.'));
            },
        );
    }

    private fillTimeline(list: HTMLOListElement, place: PlaceTimeline, recommendation: LocatedRecommendation, year: number): void {
        const chart = buildTimeline(place.stores, recommendation, {
            year, minYear: this.options.minYear, today: this.options.today,
        });
        list.removeAttribute('aria-busy');
        list.setAttribute('aria-label', `${chart.axisStart}년부터 지금까지 이 자리의 가게`);
        list.replaceChildren(...chart.rows.map((row) => h('li', { class: `timeline__row timeline__row--${row.role}` },
            h('span', { class: 'timeline__name', title: row.name }, row.name),
            h('span', { class: 'timeline__track', 'aria-hidden': 'true' },
                h('span', { class: 'timeline__bar', style: `left: ${row.left}%; width: ${row.width}%` }),
                h('span', { class: 'timeline__mark', style: `left: ${chart.markLeft}%` }),
            ),
            h('span', { class: 'timeline__period' }, row.period),
        )));
    }
}

function flash(button: HTMLButtonElement, label: string, feedback: HTMLElement, message: string): void {
    const original = button.dataset['label'] ?? button.textContent ?? '';
    button.dataset['label'] = original;
    button.textContent = label;
    feedback.textContent = message;
    window.setTimeout(() => {
        button.textContent = original;
    }, FEEDBACK_MS);
}

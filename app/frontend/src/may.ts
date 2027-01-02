import { byId, h } from './dom.ts';
import { describeThenShort, type SiteView } from './format.ts';

export class MayView {
    private readonly container = byId('may-list', HTMLDivElement);

    showLoading(): void {
        this.container.setAttribute('aria-busy', 'true');
        this.container.replaceChildren(h('p', { class: 'muted' }, '사적지 곁의 가게를 찾고 있어요.'));
    }

    showError(): void {
        this.container.removeAttribute('aria-busy');
        this.container.replaceChildren(h('p', { class: 'muted' }, '사적지 정보를 불러오지 못했어요.'));
    }

    /** locating: 아직 가게 지번 주소를 다 받지 못했으면 true. 그동안 "근처 가게 없음"이라고 말하지 않는다. */
    render(views: readonly SiteView[], year: number, locating: boolean): void {
        this.container.removeAttribute('aria-busy');
        this.container.replaceChildren(...views.map(({ site, near }) => {
            let footer: HTMLElement;
            if (site.memorial) {
                footer = h('span', { class: 'site__note' }, '추모 공간이라 근처 가게는 붙이지 않았어요.');
            } else if (near.length > 0) {
                footer = h('ul', { class: 'site__near' }, ...near.map((recommendation) => h('li', {},
                    h('b', {}, recommendation.name),
                    h('span', {}, describeThenShort(recommendation, year)),
                )));
            } else {
                footer = h('span', { class: 'site__note' },
                    locating ? '근처 가게를 확인하고 있어요.' : '이번 주 AI 추천 중 같은 동 가게가 없어요.');
            }
            return h('article', { class: 'site' },
                h('span', { class: 'site__no' }, `5·18사적지 제${site.no}호`),
                h('h3', {}, site.name),
                h('p', {}, site.description),
                footer,
            );
        }));
    }
}

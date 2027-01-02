import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import {
    buildTimeline, countKinds, describeThen, formatDate, isLocated, matchSites, namedStores, shortAddress,
    yearFraction, yearsAgoLabel,
} from '../src/format.ts';
import type { LocatedRecommendation, MaySite, Recommendation, Store } from '../src/types.ts';

const store = (name: string, openedOn: string, closedOn: string | null = null, address = '광주광역시 동구 금남로 245'): Store =>
    ({ name, address, openedOn, closedOn });

const located = (overrides: Partial<LocatedRecommendation> = {}): LocatedRecommendation => ({
    id: 'pick-1',
    name: '대인동 국밥집',
    mentionCount: 5,
    averageRank: 1.8,
    status: 'DIFFERENT_STORE',
    placeId: 10,
    currentStore: store('대인동 국밥집', '2016-02-01'),
    thenStores: [store('충장다방', '2003-04-01', '2014-09-30')],
    message: "AI 추천 맛집 '대인동 국밥집', 2009년에 '충장다방' 있던 자리야. (광주광역시 동구 금남로 245)",
    ...overrides,
});

describe('describeThen', () => {
    it('그해 다른 가게가 있었으면 가게 이름을 보여 준다', () => {
        assert.deepEqual(describeThen(located(), 2009), { kind: 'diff', label: '2009년엔 이 자리에', value: '충장다방' });
    });

    it('그해 가게가 셋 이상이면 두 곳만 이름을 쓰고 나머지는 센다 (서버 ShareMessage와 같은 규칙)', () => {
        const stores = [store('가', '2000-01-01'), store('나', '2000-01-01'), store('다', '2000-01-01')];
        assert.equal(namedStores(stores), '가, 나 외 1곳');
    });

    it('같은 가게와 기록 없음을 구분한다', () => {
        assert.equal(describeThen(located({ status: 'SAME_STORE' }), 2020).kind, 'same');
        assert.equal(describeThen(located({ status: 'NO_RECORD', thenStores: [] }), 1995).value, '음식점 기록 없음');
    });

    it('자리를 못 정한 추천은 목록에서 빠지고 개수에도 들어가지 않는다', () => {
        const ambiguous: Recommendation = { ...located(), status: 'AMBIGUOUS', placeId: null, currentStore: null, message: null };
        const list = [located(), ambiguous].filter(isLocated);
        assert.deepEqual(countKinds(list, 2009), { diff: 1, same: 0, none: 0 });
    });
});

describe('문구', () => {
    it('몇 년 전인지 센다', () => {
        assert.equal(yearsAgoLabel(2009, 2027), '18년 전');
        assert.equal(yearsAgoLabel(2027, 2027), '올해');
    });

    it('측정 주를 한국어 날짜로 바꾼다', () => {
        assert.equal(formatDate('2026-12-28'), '2026년 12월 28일');
    });

    it('옛 주소와 통합특별시 주소 모두 시·도 이름을 뺀다', () => {
        assert.equal(shortAddress('광주광역시 동구 금남로 245'), '동구 금남로');
        assert.equal(shortAddress('전남광주통합특별시 동구 금남로 245'), '동구 금남로');
    });
});

describe('buildTimeline', () => {
    const stores = [
        { name: '광주식당', openedOn: '1996-03-01', closedOn: '2002-11-30' },
        { name: '충장다방', openedOn: '2003-04-01', closedOn: '2014-09-30' },
        { name: '대인동 국밥집', openedOn: '2016-02-01', closedOn: null },
    ];

    it('그해 가게, 지금 가게, 지난 가게를 나눈다', () => {
        const chart = buildTimeline(stores, located(), { year: 2009, minYear: 1990, today: '2027-01-02' });
        assert.deepEqual(chart.rows.map((row) => row.role), ['past', 'then', 'current']);
        assert.equal(chart.rows[2]?.period, '2016 – 지금');
    });

    it('막대는 축 안에 있고, 고른 해 표시는 그해 한가운데에 있다', () => {
        const chart = buildTimeline(stores, located(), { year: 2009, minYear: 1990, today: '2027-01-02' });
        for (const row of chart.rows) {
            assert.ok(row.left >= 0 && row.left + row.width <= 100.0001, `${row.name}: ${row.left} + ${row.width}`);
        }
        assert.equal(chart.axisStart, 1990);
        assert.equal(chart.axisEnd, 2028);
        assert.equal(chart.markLeft, Math.round(((2009.5 - 1990) / 38) * 1000) / 10);
    });

    it('주인이 바뀌어 다시 신고한 같은 이름 가게도 지금 가게 색으로 칠한다', () => {
        const reopened = [
            { name: '송정 떡갈비', openedOn: '1998-05-01', closedOn: '2011-01-31' },
            { name: '송정 떡갈비', openedOn: '2011-02-01', closedOn: null },
        ];
        const recommendation = located({
            name: '송정 떡갈비',
            status: 'SAME_STORE',
            currentStore: store('송정 떡갈비', '2011-02-01'),
            thenStores: [store('송정 떡갈비', '1998-05-01', '2011-01-31')],
        });
        const chart = buildTimeline(reopened, recommendation, { year: 2005, minYear: 1990, today: '2027-01-02' });
        assert.deepEqual(chart.rows.map((row) => row.role), ['now', 'current']);
    });

    it('날짜를 연 단위 소수로 바꾼다', () => {
        assert.equal(yearFraction('2000-01-01'), 2000);
        assert.ok(Math.abs(yearFraction('2001-07-02') - 2001.5) < 0.01);
    });
});

describe('matchSites', () => {
    const sites: MaySite[] = [
        { no: 5, name: '옛 전남도청', description: '', districts: ['동구 광산동'] },
        { no: 24, name: '5·18구묘지', description: '', districts: ['북구 운정동'], memorial: true },
    ];

    it('지번 주소의 구·동이 같으면 사적지 곁으로 본다. 통합특별시 주소도 맞춘다', () => {
        const near = located({ placeId: 1 });
        const far = located({ id: 'pick-2', placeId: 2 });
        const addresses = new Map([[1, '전남광주통합특별시 동구  광산동 13'], [2, '광주광역시 서구 치평동 1']]);
        const [dochung] = matchSites(sites, [near, far], (placeId) => addresses.get(placeId));
        assert.deepEqual(dochung?.near, [near]);
    });

    it('추모 공간에는 가게를 붙이지 않는다', () => {
        const views = matchSites(sites, [located({ placeId: 3 })], () => '광주광역시 북구 운정동 1');
        assert.deepEqual(views[1]?.near, []);
    });

    it('지번 주소를 아직 모르는 가게는 붙이지 않는다', () => {
        const views = matchSites(sites, [located()], () => undefined);
        assert.deepEqual(views[0]?.near, []);
    });
});

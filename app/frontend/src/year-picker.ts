import { byId } from './dom.ts';
import { yearsAgoLabel } from './format.ts';

export interface YearPickerOptions {
    min: number;
    max: number;
    initial: number;
    /** 숫자는 바로 바꾸고, 목록 요청은 손을 뗀 뒤 이만큼 기다렸다가 보낸다. */
    debounceMs: number;
    onSettle: (year: number) => void;
}

/**
 * 떠난 해 고르기. 슬라이더를 끌면 input 이벤트가 수십 번 나온다.
 * GenRank 목록은 서버가 해와 상관없이 캐시하지만, 해마다 가게 기록을 다시 맞추는 DB 조회가 돈다.
 * 그래서 요청은 손을 멈춘 뒤 한 번만 보낸다.
 */
export class YearPicker {
    private readonly value = byId('year-value', HTMLOutputElement);
    private readonly range = byId('year-range', HTMLInputElement);
    private readonly prev = byId('year-prev', HTMLButtonElement);
    private readonly next = byId('year-next', HTMLButtonElement);
    private readonly ago = byId('year-ago', HTMLElement);
    private readonly options: YearPickerOptions;
    private timer: number | undefined;
    private year: number;

    constructor(options: YearPickerOptions) {
        this.options = options;
        this.year = options.initial;
        this.range.min = String(options.min);
        this.range.max = String(options.max);

        this.range.addEventListener('input', () => this.set(Number(this.range.value)));
        this.prev.addEventListener('click', () => this.set(this.year - 1));
        this.next.addEventListener('click', () => this.set(this.year + 1));
        this.paint();
    }

    get current(): number {
        return this.year;
    }

    private set(year: number): void {
        const clamped = Math.min(this.options.max, Math.max(this.options.min, Math.round(year)));
        if (clamped === this.year) {
            return;
        }
        this.year = clamped;
        this.paint();
        window.clearTimeout(this.timer);
        this.timer = window.setTimeout(() => this.options.onSettle(this.year), this.options.debounceMs);
    }

    private paint(): void {
        const text = String(this.year);
        this.value.value = text;
        this.range.value = text;
        this.range.setAttribute('aria-valuetext', `${text}년`);
        this.prev.disabled = this.year <= this.options.min;
        this.next.disabled = this.year >= this.options.max;
        this.ago.textContent = yearsAgoLabel(this.year, this.options.max);
        for (const slot of document.querySelectorAll<HTMLElement>('[data-year]')) {
            slot.textContent = text;
        }
    }
}

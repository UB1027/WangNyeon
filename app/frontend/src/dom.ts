// 화면 조립용 작은 도우미. 서버나 GenRank에서 온 글자는 textContent로만 넣는다 (innerHTML 금지).

type AttrValue = string | number | boolean | null | undefined;
type Child = Node | string | number | null | undefined | false;

export function h<K extends keyof HTMLElementTagNameMap>(
    tag: K,
    attrs: Record<string, AttrValue> = {},
    ...children: Child[]
): HTMLElementTagNameMap[K] {
    const element = document.createElement(tag);
    for (const [name, value] of Object.entries(attrs)) {
        if (value === false || value === null || value === undefined) {
            continue;
        }
        element.setAttribute(name, value === true ? '' : String(value));
    }
    append(element, children);
    return element;
}

export function append(parent: Node, children: Child[]): void {
    for (const child of children) {
        if (child === null || child === undefined || child === false) {
            continue;
        }
        parent.appendChild(child instanceof Node ? child : document.createTextNode(String(child)));
    }
}

/** id로 요소를 찾고 종류까지 확인한다. 템플릿과 스크립트가 어긋나면 바로 알 수 있게 던진다. */
export function byId<T extends HTMLElement>(id: string, type: abstract new () => T): T {
    const element = document.getElementById(id);
    if (!(element instanceof type)) {
        throw new Error(`#${id} 요소가 없거나 ${type.name}가 아닙니다. 템플릿을 확인해 주세요.`);
    }
    return element;
}

const SVG_NS = 'http://www.w3.org/2000/svg';

/** 선으로 그린 아이콘. 꾸밈용이라 보조 기술에서는 숨긴다. */
export function icon(path: string, className = '', size = 20): SVGSVGElement {
    const svg = document.createElementNS(SVG_NS, 'svg');
    svg.setAttribute('width', String(size));
    svg.setAttribute('height', String(size));
    svg.setAttribute('viewBox', '0 0 24 24');
    svg.setAttribute('fill', 'none');
    svg.setAttribute('stroke', 'currentColor');
    svg.setAttribute('stroke-width', '2.2');
    svg.setAttribute('stroke-linecap', 'round');
    svg.setAttribute('stroke-linejoin', 'round');
    svg.setAttribute('aria-hidden', 'true');
    if (className) {
        svg.setAttribute('class', className);
    }
    const shape = document.createElementNS(SVG_NS, 'path');
    shape.setAttribute('d', path);
    svg.appendChild(shape);
    return svg;
}

export const CHEVRON_DOWN = 'M6 9l6 6 6-6';

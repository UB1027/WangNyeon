/** 문장을 클립보드에 넣는다. HTTPS가 아니거나 권한이 없으면 예전 방식으로 한 번 더 시도한다. */
export async function copyText(text: string): Promise<boolean> {
    if (navigator.clipboard && window.isSecureContext) {
        try {
            await navigator.clipboard.writeText(text);
            return true;
        } catch {
            // 아래 방식으로 넘어간다.
        }
    }
    const textarea = document.createElement('textarea');
    textarea.value = text;
    textarea.setAttribute('readonly', '');
    textarea.style.position = 'fixed';
    textarea.style.opacity = '0';
    document.body.appendChild(textarea);
    textarea.select();
    try {
        return document.execCommand('copy');
    } catch {
        return false;
    } finally {
        textarea.remove();
    }
}

export type ShareOutcome = 'shared' | 'copied' | 'cancelled' | 'failed';

/** 휴대폰이면 공유 시트를 띄우고, 아니면 링크를 복사한다. */
export async function shareLink(data: { title: string; text: string; url: string }): Promise<ShareOutcome> {
    if (typeof navigator.share === 'function' && navigator.canShare?.(data) !== false) {
        try {
            await navigator.share(data);
            return 'shared';
        } catch (error) {
            if (error instanceof DOMException && error.name === 'AbortError') {
                return 'cancelled';
            }
            // 공유 시트를 못 띄우면 복사로 넘어간다.
        }
    }
    return (await copyText(data.url)) ? 'copied' : 'failed';
}

/**
 * The exercise syntax, as the server reads it: each blank is `[[answer]]`, more accepted answers split by `|`.
 * Used here only to preview what the owner types; the server checks and marks.
 */
export type GapFillPreview = { ok: true; blanks: string[][] } | { ok: false; error: string };

export function previewGapFill(text: string): GapFillPreview {
  const blanks: string[][] = [];
  let at = 0;
  while (at < text.length) {
    const open = text.indexOf("[[", at);
    const stray = text.indexOf("]]", at);
    if (stray >= 0 && (open < 0 || stray < open)) return { ok: false, error: 'Có "]]" mà không có "[[" mở trước' };
    if (open < 0) break;
    const close = text.indexOf("]]", open + 2);
    const inside = close < 0 ? "" : text.slice(open + 2, close);
    if (close < 0 || inside.includes("[[")) return { ok: false, error: 'Có "[[" chưa đóng bằng "]]"' };
    const accepted = inside
      .split("|")
      .map((s) => s.trim())
      .filter(Boolean);
    if (accepted.length === 0) return { ok: false, error: `Chỗ trống số ${blanks.length + 1} chưa có đáp án` };
    blanks.push(accepted);
    at = close + 2;
  }
  return { ok: true, blanks };
}

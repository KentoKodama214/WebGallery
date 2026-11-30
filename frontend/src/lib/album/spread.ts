/**
 * アルバムの見開きの計算
 *
 * ページは見開きの片面を1ページと数える。実物のアルバムと同じく、1ページ目は表紙をめくった右側から始め、
 * 見開き s（0始まり）の左に (2s-1) ページ目、右に 2s ページ目（いずれも0始まりの位置）を置く。
 * 最初の見開きは左が、ページ数が偶数の場合の最後の見開きは右が空く。
 */

/**
 * 見開きの数を取得する
 *
 * @param pageCount ページ数
 * @returns 見開きの数（ページがない場合は0）
 */
export function getSpreadCount(pageCount: number): number {
  return pageCount <= 0 ? 0 : Math.floor(pageCount / 2) + 1;
}

/**
 * 見開きの左右のページの位置を取得する
 *
 * @param spread 見開きの位置（0始まり）
 * @param pageCount ページ数
 * @returns 左右のページの位置（0始まり）。ページがない側は null
 */
export function getSpreadPages(
  spread: number,
  pageCount: number
): { left: number | null; right: number | null } {
  const inRange = (index: number) => (index >= 0 && index < pageCount ? index : null);
  return { left: inRange(spread * 2 - 1), right: inRange(spread * 2) };
}

/**
 * ページを含む見開きの位置を取得する
 *
 * @param pageIndex ページの位置（0始まり）
 * @returns 見開きの位置（0始まり）
 */
export function getSpreadOfPage(pageIndex: number): number {
  return Math.floor((pageIndex + 1) / 2);
}

/**
 * 見開きに表示しているページの説明（「1ページ目」「2〜3ページ目」など）を取得する
 *
 * @param spread 見開きの位置（0始まり）
 * @param pageCount ページ数
 * @returns 表示しているページの説明（ページは1始まり）
 */
export function describeSpread(spread: number, pageCount: number): string {
  const { left, right } = getSpreadPages(spread, pageCount);
  const pages = [left, right].filter((index): index is number => index !== null).map((index) => index + 1);
  if (pages.length === 0) return "";
  return pages.length === 1 ? `${pages[0]}ページ目` : `${pages[0]}〜${pages[1]}ページ目`;
}

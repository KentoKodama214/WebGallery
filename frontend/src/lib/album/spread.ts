/**
 * アルバムの見開きの計算
 *
 * ページは見開きの片面を1ページと数える。アルバムは、表紙（任意）・ページ・裏表紙（任意）を実物のアルバムと同じ順に並べた
 * 「面」の列として扱い、最初の見開きは右に先頭の面だけを、以降の見開き s（0始まり）は左に (2s-1) 番目、右に 2s 番目の面を置く。
 *
 * - 表紙がある場合は、表紙の次に表紙の裏（白紙）を置く。表紙を捲った見開きは、左が表紙の裏、右が1ページ目になる
 *   （ページがない場合は表紙の裏を置かず、表紙を捲ると裏表紙になる）
 * - 裏表紙がある場合は、裏表紙が見開きの左に来るよう、必要なら直前に裏表紙の裏（白紙）を置く。最後の見開きは左が裏表紙、右が空く
 */

/**
 * アルバムの面（見開きの片側に描画するもの）
 *
 * - page: アルバムのページ（0始まりの位置）
 * - cover: 表紙
 * - backCover: 裏表紙
 * - blank: 表紙・裏表紙の裏（白紙）
 */
export type AlbumFace =
  | { kind: "page"; index: number }
  | { kind: "cover" }
  | { kind: "backCover" }
  | { kind: "blank" };

/**
 * アルバムの面の列を作る
 *
 * @param pageCount ページ数
 * @param options 表紙・裏表紙を付けるかどうか
 * @returns 表紙から裏表紙までの面（実物のアルバムの順）
 */
export function buildAlbumFaces(
  pageCount: number,
  { cover = false, backCover = false }: { cover?: boolean; backCover?: boolean } = {}
): AlbumFace[] {
  const faces: AlbumFace[] = [];
  if (cover) {
    faces.push({ kind: "cover" });
    // ページがない場合は、表紙を捲るとすぐ裏表紙になるよう、表紙の裏を置かない
    if (pageCount > 0) faces.push({ kind: "blank" });
  }
  for (let index = 0; index < pageCount; index++) faces.push({ kind: "page", index });
  if (backCover) {
    // 裏表紙は見開きの左（奇数番目の面）に置く。次の面が右になる場合は、裏表紙の裏（白紙）を挟む
    if (faces.length % 2 === 0) faces.push({ kind: "blank" });
    faces.push({ kind: "backCover" });
  }
  return faces;
}

/**
 * 見開きの数を取得する
 *
 * @param faceCount 面の数
 * @returns 見開きの数（面がない場合は0）
 */
export function getSpreadCount(faceCount: number): number {
  return faceCount <= 0 ? 0 : Math.floor(faceCount / 2) + 1;
}

/**
 * 見開きの左右の面を取得する
 *
 * @param faces 面の列
 * @param spread 見開きの位置（0始まり）
 * @returns 左右の面。面がない側は null
 */
export function getSpreadFaces(
  faces: AlbumFace[],
  spread: number
): { left: AlbumFace | null; right: AlbumFace | null } {
  const at = (index: number) => (index >= 0 && index < faces.length ? faces[index] : null);
  return { left: at(spread * 2 - 1), right: at(spread * 2) };
}

/**
 * 見開きに表示しているもの（「表紙」「1ページ目」「2〜3ページ目」「裏表紙」など）を説明する
 *
 * ページがある場合はページ番号（1始まり）を、ない場合は表紙・裏表紙を説明する。
 *
 * @param sides 見開きの左右の面
 * @returns 説明（説明するものがない場合は空文字）
 */
export function describeSpread(sides: { left: AlbumFace | null; right: AlbumFace | null }): string {
  const faces = [sides.left, sides.right].filter((face): face is AlbumFace => face !== null);
  const pages = faces.flatMap((face) => (face.kind === "page" ? [face.index + 1] : []));
  if (pages.length > 0) {
    return pages.length === 1 ? `${pages[0]}ページ目` : `${pages[0]}〜${pages[pages.length - 1]}ページ目`;
  }
  if (faces.some((face) => face.kind === "cover")) return "表紙";
  if (faces.some((face) => face.kind === "backCover")) return "裏表紙";
  return "";
}

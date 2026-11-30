/**
 * アルバム型のポートフォリオ単位の設定（ページのサイズ・ページの一覧）
 *
 * ページは見開きの片面を1ページと数え、各ページは額縁型と同じく、選んだ額縁テンプレートの額縁定義のコピー・
 * コピー元の額縁テンプレート番号・メッセージ枠ごとの文面を持つ。表紙（任意）もページと同じ構造で、1つ目・2つ目のメッセージ枠には
 * 表示時にテーマ・説明文を入れる（未設定の場合は写真なしの既定の表紙を表示する）。裏表紙（任意）もページと同じ構造で、
 * 文面はページと同じく入力したものを表示する（未設定の場合は写真なしの既定の裏表紙を表示する）。
 * 写真は表示順に、表紙の写真枠、先頭のページの写真枠、裏表紙の写真枠の順に当てはめる。
 * 構造・値の範囲はバックエンドの `AlbumTemplateSettingsPolicy` と一致させる（バックエンドは範囲外の値を受け付けない）。
 */

import {
  parseFrameDefinition,
  toFrameDefinitionJson,
  type FrameDefinition,
  type FrameSize,
} from "@/lib/frame/definition";

/** 1つのアルバムに作成できるページ数の上限（バックエンドと一致させる） */
export const ALBUM_PAGE_MAX_SIZE = 100;

/** アルバムのページ */
export interface AlbumPageValue {
  /** コピー元の額縁テンプレート番号（表示には使わない。不明な場合は null） */
  frameTemplateNo: number | null;
  /** 選択時にコピーした額縁定義 */
  definition: FrameDefinition;
  /** メッセージ枠ごとの文面（メッセージ枠の順） */
  messages: string[];
}

/** アルバムの設定 */
export interface AlbumSettingsValue {
  /** ページのサイズ（mm。全ページ共通） */
  pageSize: FrameSize;
  /** 表紙に適用した額縁（未設定の場合は null。写真なしの既定の表紙を表示する） */
  cover: AlbumPageValue | null;
  pages: AlbumPageValue[];
  /** 裏表紙に適用した額縁（未設定の場合は null。写真なしの既定の裏表紙を表示する） */
  backCover: AlbumPageValue | null;
}

/** 表紙のメッセージ枠のうち、テーマ・説明文を自動で入れる枠の数（1つ目：テーマ、2つ目：説明文） */
export const ALBUM_COVER_AUTO_MESSAGE_COUNT = 2;

/** ページのサイズの選択肢 */
export interface AlbumPageSizePreset {
  label: string;
  size: FrameSize;
}

/**
 * ページのサイズの選択肢（市販のフォトアルバム・フォトブックで一般的な片面のサイズ）
 *
 * 見開きで横長に表示するため、片面は縦長・正方形を中心に並べる。
 */
export const ALBUM_PAGE_SIZE_PRESETS: AlbumPageSizePreset[] = [
  { label: "A4 縦（210×297mm）", size: { width: 210, height: 297 } },
  { label: "A5 縦（148×210mm）", size: { width: 148, height: 210 } },
  { label: "B5 縦（182×257mm）", size: { width: 182, height: 257 } },
  { label: "A4 横（297×210mm）", size: { width: 297, height: 210 } },
  { label: "A5 横（210×148mm）", size: { width: 210, height: 148 } },
  { label: "正方形（210×210mm）", size: { width: 210, height: 210 } },
  { label: "正方形（150×150mm）", size: { width: 150, height: 150 } },
];

/** 新しく作るアルバムのページのサイズ（A4縦） */
export const DEFAULT_ALBUM_PAGE_SIZE: FrameSize = { width: 210, height: 297 };

/** ページのサイズの範囲（mm。バックエンドの検証と一致させる） */
const PAGE_SIZE_MIN = 50;
const PAGE_SIZE_MAX = 3000;

/**
 * ページのサイズとして使える値かどうかを判定する
 *
 * @param value 値
 * @returns 範囲内の有限な数値の場合、true
 */
function isPageLength(value: unknown): value is number {
  return (
    typeof value === "number" && Number.isFinite(value) && value >= PAGE_SIZE_MIN && value <= PAGE_SIZE_MAX
  );
}

/**
 * ポートフォリオ詳細APIのポートフォリオ単位の設定（JSON）から、アルバムの設定を取り出す
 *
 * ページのサイズが不正な場合は既定のサイズにし、オブジェクトでない・額縁定義のないページは取り除く。
 *
 * @param templateSettings ポートフォリオ単位の設定
 * @returns アルバムの設定
 */
export function parseAlbumSettings(templateSettings: Record<string, unknown>): AlbumSettingsValue {
  const size = templateSettings.pageSize as { width?: unknown; height?: unknown } | undefined;
  const pageSize =
    size && typeof size === "object" && isPageLength(size.width) && isPageLength(size.height)
      ? { width: size.width, height: size.height }
      : { ...DEFAULT_ALBUM_PAGE_SIZE };
  const rawPages = Array.isArray(templateSettings.pages) ? templateSettings.pages : [];
  const pages = rawPages.filter(isPageSettings).map(parsePage);
  const cover = isPageSettings(templateSettings.cover) ? parsePage(templateSettings.cover) : null;
  const backCover = isPageSettings(templateSettings.backCover) ? parsePage(templateSettings.backCover) : null;
  return { pageSize, cover, pages, backCover };
}

/**
 * 額縁定義を持つページ・表紙の設定（JSON）かどうかを判定する
 *
 * @param value 値
 * @returns オブジェクトで額縁定義を持つ場合、true
 */
function isPageSettings(value: unknown): value is Record<string, unknown> {
  return !!value && typeof value === "object" && !!(value as { frame?: unknown }).frame;
}

/**
 * ページ・表紙の設定（JSON）を取り出す
 *
 * @param page ページ・表紙の設定
 * @returns ページ
 */
function parsePage(page: Record<string, unknown>): AlbumPageValue {
  const messages = Array.isArray(page.messages) ? page.messages : [];
  return {
    frameTemplateNo: typeof page.frameTemplateNo === "number" ? page.frameTemplateNo : null,
    definition: parseFrameDefinition(page.frame),
    messages: messages.map((message) => (typeof message === "string" ? message : "")),
  };
}

/**
 * アルバムの設定を、保存するポートフォリオ単位の設定（JSON）に変換する
 *
 * 文面はメッセージ枠の数に揃えて送る（バックエンドはメッセージ枠の数を超える文面を受け付けない）。
 * 表紙の1つ目・2つ目の文面は表示時にテーマ・説明文を入れるため、空で送る。表紙・裏表紙が未設定の場合は項目を送らない。
 *
 * @param settings アルバムの設定
 * @returns ポートフォリオ単位の設定
 */
export function toAlbumSettingsJson(settings: AlbumSettingsValue): Record<string, unknown> {
  const toPageJson = (page: AlbumPageValue, autoMessageCount = 0) => ({
    ...(page.frameTemplateNo !== null ? { frameTemplateNo: page.frameTemplateNo } : {}),
    frame: toFrameDefinitionJson(page.definition),
    messages: page.definition.texts.map((_, index) =>
      index < autoMessageCount ? "" : (page.messages[index] ?? "")
    ),
  });
  return {
    pageSize: { width: settings.pageSize.width, height: settings.pageSize.height },
    ...(settings.cover !== null
      ? { cover: toPageJson(settings.cover, ALBUM_COVER_AUTO_MESSAGE_COUNT) }
      : {}),
    pages: settings.pages.map((page) => toPageJson(page)),
    ...(settings.backCover !== null ? { backCover: toPageJson(settings.backCover) } : {}),
  };
}

/**
 * 表紙に表示する文面（1つ目にテーマ、2つ目に説明文、3つ目以降は入力した文面）を取得する
 *
 * @param cover 表紙
 * @param theme テーマ
 * @param description 説明文
 * @returns メッセージ枠の順の文面
 */
export function getCoverMessages(cover: AlbumPageValue, theme: string, description: string): string[] {
  const auto = [theme, description];
  return cover.definition.texts.map((_, index) =>
    index < ALBUM_COVER_AUTO_MESSAGE_COUNT ? auto[index] : (cover.messages[index] ?? "")
  );
}

/**
 * 額縁テンプレートの額縁定義から、新しいページを作る
 *
 * @param frameTemplateNo コピー元の額縁テンプレート番号
 * @param frameDefinition 額縁テンプレートの額縁定義（API の JSON）
 * @returns 文面が空のページ
 */
export function createAlbumPage(frameTemplateNo: number, frameDefinition: unknown): AlbumPageValue {
  const definition = parseFrameDefinition(frameDefinition);
  return { frameTemplateNo, definition, messages: definition.texts.map(() => "") };
}

/**
 * ページごとに、当てはめる写真の先頭の位置（表示順の何枚目から使うか）を取得する
 *
 * @param pages ページの一覧
 * @param start 先頭のページに当てはめる写真の位置（表紙の写真枠の数。表紙の写真の続きから当てはめる）
 * @returns ページの順の、写真の先頭の位置（0始まり）
 */
export function getPagePhotoOffsets(pages: { definition: FrameDefinition }[], start = 0): number[] {
  let offset = start;
  return pages.map((page) => {
    const start = offset;
    offset += page.definition.slots.length;
    return start;
  });
}

/**
 * 表紙・裏表紙の写真枠の数を取得する
 *
 * @param cover 表紙・裏表紙（未設定の場合は null）
 * @returns 写真枠の数（未設定の場合は0）
 */
export function countCoverSlots(cover: { definition: FrameDefinition } | null): number {
  return cover?.definition.slots.length ?? 0;
}

/**
 * 表紙・全ページ・裏表紙の写真枠の数の合計を取得する
 *
 * @param album 表紙・ページの一覧・裏表紙
 * @returns 写真枠の数の合計
 */
export function countAlbumSlots(album: Pick<AlbumSettingsValue, "cover" | "pages" | "backCover">): number {
  return album.pages.reduce(
    (sum, page) => sum + page.definition.slots.length,
    countCoverSlots(album.cover) + countCoverSlots(album.backCover)
  );
}

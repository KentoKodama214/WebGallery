import type { AccountViewCount, ItemViewCount, ViewStatisticsTarget } from "@/lib/api/client";

/** 集計期間の初期値の日数（今日を含む直近30日） */
export const DEFAULT_PERIOD_DAYS = 30;

/** 日本時間（UTC+9）のオフセット（ミリ秒） */
const JST_OFFSET_MS = 9 * 60 * 60 * 1000;

/** 1日（ミリ秒） */
const DAY_MS = 24 * 60 * 60 * 1000;

/**
 * 日時を日本時間の日付文字列（YYYY-MM-DD）に変換する
 *
 * backendは集計期間を日本時間の日付として扱うため、閲覧者の端末のタイムゾーンによらず日本時間で表す
 *
 * @param date 日時
 * @returns 日本時間の日付文字列
 */
export const toJstDateString = (date: Date): string =>
  new Date(date.getTime() + JST_OFFSET_MS).toISOString().slice(0, 10);

/**
 * 集計期間の初期値（今日を含む直近30日。日本時間）を返す
 *
 * @param now 現在日時
 * @returns 開始日・終了日
 */
export const defaultPeriod = (now: Date): { fromDate: string; toDate: string } => ({
  fromDate: toJstDateString(new Date(now.getTime() - (DEFAULT_PERIOD_DAYS - 1) * DAY_MS)),
  toDate: toJstDateString(now),
});

/** 国名の表示用（日本語） */
const regionNames =
  typeof Intl !== "undefined" && "DisplayNames" in Intl
    ? new Intl.DisplayNames(["ja"], { type: "region" })
    : null;

/**
 * 国コード（ISO 3166-1 alpha-2）を表示用の国名に変換する
 *
 * @param country 国コード（IPアドレスから解決できなかった場合は空文字）
 * @returns 表示用の国名（例: 「日本（JP）」。解決できなかった場合は「不明」）
 */
export const toCountryLabel = (country: string): string => {
  if (!country) return "不明";
  let name: string | undefined;
  try {
    name = regionNames?.of(country);
  } catch {
    // 形式が不正なコードは国コードのまま表示する
    name = undefined;
  }
  return name && name !== country ? `${name}（${country}）` : country;
};

/**
 * 閲覧対象（写真詳細・ポートフォリオの公開ページ）のURLを返す
 *
 * @param target 集計対象
 * @param accountId 閲覧対象の所有者のアカウントID
 * @param itemNo 写真番号またはポートフォリオ番号
 * @returns 写真詳細ページまたはポートフォリオ公開ページ（詳細）のURL
 */
export const toItemPageUrl = (
  target: ViewStatisticsTarget,
  accountId: string,
  itemNo: number
): string =>
  target === "photos"
    ? `/photo/${encodeURIComponent(accountId)}/photo_detail?photoNo=${itemNo}`
    : `/portfolio/${encodeURIComponent(accountId)}/${itemNo}`;

/**
 * アカウントの一覧ページ（写真一覧・ポートフォリオ公開ページ）のURLを返す
 *
 * @param target 集計対象
 * @param accountId アカウントID
 * @returns 写真一覧ページまたはポートフォリオ公開ページ（一覧）のURL
 */
export const toAccountPageUrl = (target: ViewStatisticsTarget, accountId: string): string =>
  target === "photos"
    ? `/photo/${encodeURIComponent(accountId)}/photo_list`
    : `/portfolio/${encodeURIComponent(accountId)}`;

/** アカウントごとの閲覧対象別の閲覧数の内訳 */
export interface AccountBreakdown {
  account: AccountViewCount;
  /** 閲覧数の多い閲覧対象（上位のみ。閲覧数の多い順） */
  items: ItemViewCount[];
  /** 上位に入らなかった閲覧対象の閲覧数の合計 */
  otherViewCount: number;
}

/**
 * アカウントごとの閲覧数と内訳を、アカウントの閲覧数の多い順にまとめる
 *
 * 「その他」はアカウントの閲覧数から上位の閲覧対象の閲覧数を引いて求める。
 * 両者は別のSQLで集計されるため、その間に記録された閲覧で負にならないよう0で下限を取る
 *
 * @param accountRanking アカウントごとの閲覧数（閲覧数の多い順）
 * @param accountItemBreakdown アカウントごとの閲覧対象別の閲覧数（上位のみ）
 * @returns {@link AccountBreakdown}のリスト
 */
export const buildAccountBreakdowns = (
  accountRanking: AccountViewCount[],
  accountItemBreakdown: ItemViewCount[]
): AccountBreakdown[] => {
  const itemsByAccount = new Map<number, ItemViewCount[]>();
  for (const item of accountItemBreakdown) {
    const items = itemsByAccount.get(item.accountNo) ?? [];
    items.push(item);
    itemsByAccount.set(item.accountNo, items);
  }
  return accountRanking.map((account) => {
    const items = itemsByAccount.get(account.accountNo) ?? [];
    const itemTotal = items.reduce((sum, item) => sum + item.viewCount, 0);
    return { account, items, otherViewCount: Math.max(0, account.viewCount - itemTotal) };
  });
};

/**
 * 閲覧数を表示用の文字列に変換する
 *
 * @param viewCount 閲覧数
 * @returns 3桁区切りの文字列
 */
export const formatViewCount = (viewCount: number): string => viewCount.toLocaleString("ja-JP");

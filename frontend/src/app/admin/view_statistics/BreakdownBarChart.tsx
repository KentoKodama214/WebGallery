import { formatViewCount, type AccountBreakdown } from "./viewStatistics";

/**
 * 内訳の順位ごとの色（1位が最も濃い青の順序ランプ。白背景でも最も淡い色が2:1以上のコントラストを持つ）
 *
 * 写真・ポートフォリオはアカウントごとに異なるため、色は項目ではなくアカウント内の順位を表す
 */
export const BREAKDOWN_RANK_COLORS = ["#104281", "#1c5cab", "#2a78d6", "#5598e7", "#86b6ef"];

/** 「その他」の色（無彩色） */
export const BREAKDOWN_OTHER_COLOR = "#a8a7a1";

interface BreakdownBarChartProps {
  /** グラフの名前（読み上げ用） */
  title: string;
  /** 閲覧対象の呼び方（「写真」「ポートフォリオ」） */
  itemName: string;
  /** アカウントの閲覧数の多い順の内訳 */
  breakdowns: AccountBreakdown[];
  /** テスト用の識別子 */
  testId: string;
}

/**
 * アカウントごとの閲覧数を、閲覧対象別に積み上げた横棒グラフ
 *
 * 棒の長さは最も多いアカウントを100%とする。棒の下に各区分の名前と閲覧数を文字で表示する（色だけで情報を伝えない）
 */
export function BreakdownBarChart({ title, itemName, breakdowns, testId }: BreakdownBarChartProps) {
  if (breakdowns.length === 0) {
    return <p className="text-sm text-gray-600">期間内の閲覧はありません。</p>;
  }
  const max = Math.max(...breakdowns.map((b) => b.account.viewCount), 1);

  return (
    <div className="flex flex-col gap-3">
      <ul aria-label="凡例" className="flex flex-wrap gap-x-4 gap-y-1 text-xs text-gray-700">
        {BREAKDOWN_RANK_COLORS.map((color, index) => (
          <li key={color} className="flex items-center gap-1">
            <span
              className="inline-block w-3 h-3 rounded-sm"
              style={{ backgroundColor: color }}
              aria-hidden="true"
            />
            アカウント内{index + 1}位の{itemName}
          </li>
        ))}
        <li className="flex items-center gap-1">
          <span
            className="inline-block w-3 h-3 rounded-sm"
            style={{ backgroundColor: BREAKDOWN_OTHER_COLOR }}
            aria-hidden="true"
          />
          その他
        </li>
      </ul>
      <ol aria-label={title} data-testid={testId} className="flex flex-col gap-3">
        {breakdowns.map(({ account, items, otherViewCount }, index) => {
          const total = account.viewCount;
          const segments = [
            ...items.map((item, rank) => ({
              key: `item-${item.itemNo}`,
              label: item.itemTitle || "（タイトルなし）",
              value: item.viewCount,
              color: BREAKDOWN_RANK_COLORS[rank] ?? BREAKDOWN_OTHER_COLOR,
            })),
            ...(otherViewCount > 0
              ? [
                  {
                    key: "other",
                    label: "その他",
                    value: otherViewCount,
                    color: BREAKDOWN_OTHER_COLOR,
                  },
                ]
              : []),
          ];
          return (
            <li key={account.accountNo} className="flex flex-col gap-1">
              <div className="text-sm">
                <span className="text-gray-600 mr-1">{index + 1}.</span>
                <span className="font-medium break-all">{account.accountName}</span>
                <span className="text-xs text-gray-600 ml-1">@{account.accountId}</span>
              </div>
              <div className="flex items-center gap-2 min-w-0">
                <div
                  className="flex h-5 gap-[2px] shrink-0"
                  style={{ width: `calc((100% - 5rem) * ${total / max})`, minWidth: "2px" }}
                  aria-hidden="true"
                >
                  {segments.map((segment, segmentIndex) => (
                    <div
                      key={segment.key}
                      className={segmentIndex === segments.length - 1 ? "rounded-r" : undefined}
                      style={{
                        flexGrow: segment.value,
                        flexBasis: 0,
                        minWidth: "2px",
                        backgroundColor: segment.color,
                      }}
                      title={`${segment.label}: ${formatViewCount(segment.value)}件（${Math.round(
                        (segment.value / Math.max(total, 1)) * 100
                      )}%）`}
                    />
                  ))}
                </div>
                <span className="text-sm tabular-nums text-gray-900">
                  {formatViewCount(total)}
                </span>
              </div>
              <ul className="flex flex-wrap gap-x-3 gap-y-0.5 text-xs text-gray-700">
                {segments.map((segment) => (
                  <li key={segment.key} className="flex items-center gap-1 min-w-0">
                    <span
                      className="inline-block w-2.5 h-2.5 rounded-sm shrink-0"
                      style={{ backgroundColor: segment.color }}
                      aria-hidden="true"
                    />
                    <span className="break-all">{segment.label}</span>
                    <span className="tabular-nums">{formatViewCount(segment.value)}</span>
                  </li>
                ))}
              </ul>
            </li>
          );
        })}
      </ol>
    </div>
  );
}

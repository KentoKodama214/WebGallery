import Link from "next/link";
import { formatViewCount } from "./viewStatistics";

/** 横棒グラフの1行分 */
export interface RankingBarRow {
  /** 行を一意に識別するキー */
  key: string;
  /** 項目名 */
  label: string;
  /** 項目名から新しいタブで開くページのURL（任意。指定しない場合は項目名を文字だけで表示する） */
  href?: string;
  /** 補足（所有者のアカウント等。任意） */
  subLabel?: string;
  /** 閲覧数 */
  value: number;
}

interface RankingBarChartProps {
  /** グラフの名前（読み上げ用） */
  title: string;
  /** 閲覧数の多い順に並んだ行 */
  rows: RankingBarRow[];
  /** テスト用の識別子 */
  testId: string;
}

/**
 * 閲覧数の多い順の横棒グラフ
 *
 * 各行に順位・項目名・閲覧数を文字で表示し、棒の長さは最も多い行を100%とする（棒は値の補助であり、色だけで情報を伝えない）
 */
export function RankingBarChart({ title, rows, testId }: RankingBarChartProps) {
  if (rows.length === 0) {
    return <p className="text-sm text-gray-600">期間内の閲覧はありません。</p>;
  }
  const max = Math.max(...rows.map((row) => row.value), 1);

  return (
    <ol aria-label={title} data-testid={testId} className="flex flex-col gap-2">
      {rows.map((row, index) => (
        <li
          key={row.key}
          className="grid grid-cols-1 sm:grid-cols-[minmax(0,16rem)_minmax(0,1fr)] gap-x-3 gap-y-1 items-center"
        >
          <div className="min-w-0 text-sm">
            <span className="text-gray-600 mr-1">{index + 1}.</span>
            {row.href ? (
              <Link
                href={row.href}
                target="_blank"
                rel="noopener"
                aria-label={`${row.label}（新しいタブで開く）`}
                className="font-medium break-all text-blue-700 hover:underline"
              >
                {row.label}
              </Link>
            ) : (
              <span className="font-medium break-all">{row.label}</span>
            )}
            {row.subLabel && (
              <span className="block text-xs text-gray-600 truncate">{row.subLabel}</span>
            )}
          </div>
          <div className="flex items-center gap-2 min-w-0">
            <div
              className="h-5 rounded-r bg-[#2a78d6] shrink-0"
              style={{ width: `calc((100% - 5rem) * ${row.value / max})`, minWidth: "2px" }}
              title={`${row.label}: ${formatViewCount(row.value)}件`}
              aria-hidden="true"
            />
            <span className="text-sm tabular-nums text-gray-900">
              {formatViewCount(row.value)}
            </span>
          </div>
        </li>
      ))}
    </ol>
  );
}

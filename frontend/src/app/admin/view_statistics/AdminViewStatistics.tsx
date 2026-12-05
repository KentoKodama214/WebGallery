"use client";

import { useEffect, useMemo, useState } from "react";
import { useAuth } from "@/lib/auth/AuthProvider";
import {
  getAdminViewStatistics,
  type ViewStatisticsGetResponse,
  type ViewStatisticsTarget,
} from "@/lib/api/client";
import { RankingBarChart } from "./RankingBarChart";
import { BreakdownBarChart } from "./BreakdownBarChart";
import {
  buildAccountBreakdowns,
  defaultPeriod,
  toAccountPageUrl,
  toCountryLabel,
  toItemPageUrl,
} from "./viewStatistics";

/** 集計対象の選択肢 */
const TARGETS: { value: ViewStatisticsTarget; label: string; itemName: string }[] = [
  { value: "photos", label: "写真詳細", itemName: "写真" },
  { value: "portfolios", label: "ポートフォリオ", itemName: "ポートフォリオ" },
];

/** 集計期間 */
interface Period {
  fromDate: string;
  toDate: string;
}

/**
 * 管理者用アクセス解析コンポーネント
 *
 * 写真詳細・ポートフォリオ公開ページの閲覧ログを、閲覧日時の期間で絞り込み、
 * 閲覧対象ごと・アカウントごと・アカウントごとの閲覧対象別の内訳・国ごとの閲覧数を多い順にグラフで表示する
 */
export function AdminViewStatistics() {
  const { user, isAuthenticated, isLoading: isAuthLoading } = useAuth();
  const [target, setTarget] = useState<ViewStatisticsTarget>("photos");
  // 入力中の期間と、「集計」ボタンで適用済みの期間（入力のたびに再取得しない）
  const [periodInput, setPeriodInput] = useState<Period>(() => defaultPeriod(new Date()));
  const [appliedPeriod, setAppliedPeriod] = useState<Period>(periodInput);
  const [periodError, setPeriodError] = useState<string | null>(null);
  const [statistics, setStatistics] = useState<ViewStatisticsGetResponse | null>(null);
  // 表示中の集計結果の集計対象（切り替え直後は再取得が終わるまで前の結果が残るため、リンク先はこちらから作る）
  const [statisticsTarget, setStatisticsTarget] = useState<ViewStatisticsTarget>(target);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const isAdmin = user?.role === "ROLE_ADMIN";
  const canView = !isAuthLoading && isAuthenticated && isAdmin;
  const targetOption = TARGETS.find((option) => option.value === target) ?? TARGETS[0];

  useEffect(() => {
    if (!canView) return;

    // 集計対象・期間を素早く切り替えた場合に、後着の古いレスポンスで上書きしない
    let cancelled = false;
    const load = async () => {
      setIsLoading(true);
      setError(null);
      try {
        const data = await getAdminViewStatistics(
          target,
          appliedPeriod.fromDate,
          appliedPeriod.toDate
        );
        if (cancelled) return;
        setStatistics(data);
        setStatisticsTarget(target);
      } catch (err) {
        if (cancelled) return;
        setStatistics(null);
        setError(err instanceof Error ? err.message : "エラーが発生しました");
      } finally {
        if (!cancelled) setIsLoading(false);
      }
    };

    load();
    return () => {
      cancelled = true;
    };
  }, [canView, target, appliedPeriod]);

  const breakdowns = useMemo(
    () =>
      statistics
        ? buildAccountBreakdowns(statistics.accountRanking, statistics.accountItemBreakdown)
        : [],
    [statistics]
  );

  // 見出しレベル1はどの表示状態でも1つ存在させる（本体を出せない状態でも欠落させない）
  if (isAuthLoading) {
    return (
      <div className="flex justify-center items-center min-h-[200px]">
        <h1 className="sr-only">アクセス解析</h1>
        <p>読み込み中...</p>
      </div>
    );
  }

  if (!isAuthenticated || !isAdmin) {
    return (
      <div className="flex justify-center items-center min-h-[200px]">
        <h1 className="sr-only">アクセス解析</h1>
        <p className="text-red-500">管理者権限がありません。</p>
      </div>
    );
  }

  const { itemName } = targetOption;

  return (
    <div className="flex flex-col items-center py-8 gap-4">
      <h1 className="text-xl font-bold">アクセス解析</h1>

      <div className="w-full max-w-[1100px] flex flex-col gap-4 px-4">
        <div role="group" aria-label="集計対象" className="flex border-b border-gray-300">
          {TARGETS.map((option) => (
            <button
              key={option.value}
              type="button"
              aria-pressed={option.value === target}
              onClick={() => setTarget(option.value)}
              className={`px-4 py-2 text-sm -mb-px border-b-2 ${
                option.value === target
                  ? "border-[#2196F3] font-bold text-gray-900"
                  : "border-transparent text-gray-700 hover:text-gray-900"
              }`}
            >
              {option.label}
            </button>
          ))}
        </div>

        <form
          className="flex flex-wrap items-end gap-3"
          noValidate
          onSubmit={(e) => {
            e.preventDefault();
            if (!periodInput.fromDate || !periodInput.toDate) {
              setPeriodError("開始日と終了日を入力してください");
              return;
            }
            if (periodInput.fromDate > periodInput.toDate) {
              setPeriodError("開始日は終了日以前の日付を入力してください");
              return;
            }
            setPeriodError(null);
            setAppliedPeriod({ ...periodInput });
          }}
        >
          <div className="flex flex-col gap-1">
            <label htmlFor="view-statistics-from" className="text-sm text-[#444]">
              開始日
            </label>
            <input
              id="view-statistics-from"
              type="date"
              value={periodInput.fromDate}
              onChange={(e) => setPeriodInput((prev) => ({ ...prev, fromDate: e.target.value }))}
              className="border border-gray-300 rounded-sm px-2 py-1"
            />
          </div>
          <span className="pb-1.5 text-sm text-[#444]" aria-hidden="true">
            〜
          </span>
          <div className="flex flex-col gap-1">
            <label htmlFor="view-statistics-to" className="text-sm text-[#444]">
              終了日
            </label>
            <input
              id="view-statistics-to"
              type="date"
              value={periodInput.toDate}
              onChange={(e) => setPeriodInput((prev) => ({ ...prev, toDate: e.target.value }))}
              className="border border-gray-300 rounded-sm px-2 py-1"
            />
          </div>
          <button
            type="submit"
            className="px-4 py-1.5 text-sm bg-blue-700 text-white rounded hover:bg-blue-800"
          >
            集計
          </button>
          <p className="w-full text-xs text-gray-600">
            閲覧日時（日本時間）で絞り込みます。開始日・終了日を含みます。
          </p>
          {periodError && (
            <p role="alert" className="w-full text-sm text-red-500">
              {periodError}
            </p>
          )}
        </form>

        {isLoading ? (
          <div className="flex justify-center items-center min-h-[200px]">
            <p>読み込み中...</p>
          </div>
        ) : error ? (
          <div className="flex justify-center items-center min-h-[200px]">
            <p role="alert" className="text-red-500">
              {error}
            </p>
          </div>
        ) : statistics ? (
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <section className="flex flex-col gap-3 bg-white p-4 rounded shadow-sm">
              <h2 className="font-bold">{itemName}ごとの閲覧数（上位100件）</h2>
              <RankingBarChart
                title={`${itemName}ごとの閲覧数`}
                testId="item-ranking"
                rows={statistics.itemRanking.map((item) => ({
                  key: `${item.accountNo}-${item.itemNo}`,
                  label: item.itemTitle || "（タイトルなし）",
                  href: toItemPageUrl(statisticsTarget, item.accountId, item.itemNo),
                  subLabel: `${item.accountName} @${item.accountId}`,
                  value: item.viewCount,
                }))}
              />
            </section>

            <section className="flex flex-col gap-3 bg-white p-4 rounded shadow-sm">
              <h2 className="font-bold">アカウントごとの閲覧数（上位100件）</h2>
              <RankingBarChart
                title="アカウントごとの閲覧数"
                testId="account-ranking"
                rows={statistics.accountRanking.map((account) => ({
                  key: String(account.accountNo),
                  label: account.accountName,
                  href: toAccountPageUrl(statisticsTarget, account.accountId),
                  subLabel: `@${account.accountId}`,
                  value: account.viewCount,
                }))}
              />
            </section>

            <section className="flex flex-col gap-3 bg-white p-4 rounded shadow-sm">
              <h2 className="font-bold">
                アカウントごとの{itemName}別の閲覧数（上位100件）
              </h2>
              <p className="text-xs text-gray-600">
                各アカウントの閲覧数の多い{itemName}5件までを個別に表示し、残りは「その他」にまとめます。
              </p>
              <BreakdownBarChart
                title={`アカウントごとの${itemName}別の閲覧数`}
                itemName={itemName}
                testId="account-item-breakdown"
                breakdowns={breakdowns}
              />
            </section>

            <section className="flex flex-col gap-3 bg-white p-4 rounded shadow-sm">
              <h2 className="font-bold">国ごとの閲覧数</h2>
              <RankingBarChart
                title="国ごとの閲覧数"
                testId="country-ranking"
                rows={statistics.countryRanking.map((country) => ({
                  key: country.country || "unknown",
                  label: toCountryLabel(country.country),
                  value: country.viewCount,
                }))}
              />
            </section>
          </div>
        ) : null}
      </div>
    </div>
  );
}

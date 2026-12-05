"use client";

import { useEffect } from "react";
import { recordPortfolioView } from "@/lib/api/client";

interface PortfolioViewRecorderProps {
  /** ポートフォリオ所有者のアカウントID */
  accountId: string;
  /** ポートフォリオ番号 */
  portfolioNo: number;
}

/**
 * 公開ページでのポートフォリオの閲覧をバックエンドへ記録する（何も描画しない）
 *
 * ページ本体は Server Component で portfolio-api（読み取り専用）から描画するため、閲覧の記録だけを
 * ブラウザから Java のバックエンドへ送る。ブラウザから送ることで、ログイン中であればアクセストークンが付き、
 * 閲覧者のアカウント番号も記録される。遷移元は、API 呼び出しの Referer ヘッダーでは自ページになってしまうため
 * `document.referrer` を送る。
 *
 * 記録は閲覧体験に影響させないため、失敗しても何も表示しない。
 * 開発時の React Strict Mode による effect の二重実行（mount→cleanup→mount）でログが2件にならないよう、
 * cleanup 時に AbortController でリクエストそのものを中断する（写真詳細の閲覧ログと同じ方針）。
 */
export function PortfolioViewRecorder({ accountId, portfolioNo }: PortfolioViewRecorderProps) {
  useEffect(() => {
    const controller = new AbortController();
    recordPortfolioView(accountId, portfolioNo, document.referrer, controller.signal).catch(() => {
      // 記録の失敗・中断は閲覧者に見せない
    });
    return () => {
      controller.abort();
    };
  }, [accountId, portfolioNo]);

  return null;
}

import type { ReactNode } from "react";
import type { PortfolioLayout } from "@/lib/portfolio-api/types";

/** レイアウト以外に、テンプレートが表示に使うポートフォリオの情報 */
export interface PortfolioSummary {
  /** テーマ */
  theme: string;
  /** 説明文 */
  description: string;
}
import { AlbumTemplate } from "./AlbumTemplate";
import { FeatureTemplate } from "./FeatureTemplate";
import { FrameTemplate } from "./FrameTemplate";
import { GridTemplate } from "./GridTemplate";
import { MapTemplate } from "./MapTemplate";

/**
 * レイアウトの型（`__typename`）ごとの描画関数
 *
 * テンプレートを追加した場合は、`PortfolioLayout` に型を加え、ここに描画関数を追加する
 * （`PortfolioLayout` の全ての `__typename` を網羅しないと型エラーになる）。
 */
const TEMPLATE_RENDERERS: {
  [K in PortfolioLayout["__typename"]]: (
    layout: Extract<PortfolioLayout, { __typename: K }>,
    summary: PortfolioSummary
  ) => ReactNode;
} = {
  FeatureLayout: (layout) => <FeatureTemplate layout={layout} />,
  GridLayout: (layout) => <GridTemplate layout={layout} />,
  FrameLayout: (layout) => <FrameTemplate layout={layout} />,
  // アルバム型はテーマ・説明文を表紙に載せる（公開ページはアルバム型の場合、見出しにテーマ等を表示しない）
  AlbumLayout: (layout, summary) => (
    <AlbumTemplate layout={layout} theme={summary.theme} description={summary.description} />
  ),
  MapLayout: (layout) => <MapTemplate layout={layout} />,
};

/**
 * レイアウトの型に応じたテンプレートで描画する
 *
 * portfolio-api が未対応の型を返した場合（API だけ先に新しいテンプレートへ対応した場合等）は、
 * 画面全体を壊さずにメッセージを表示する。
 *
 * @param layout テンプレートごとのレイアウト
 * @param summary テーマ・説明文（表紙を持つテンプレートが使う）
 * @returns 描画結果
 */
export function renderPortfolioLayout(layout: PortfolioLayout, summary: PortfolioSummary): ReactNode {
  const render = TEMPLATE_RENDERERS[layout.__typename] as
    | ((layout: PortfolioLayout, summary: PortfolioSummary) => ReactNode)
    | undefined;
  if (!render) {
    return <p className="text-gray-700">このポートフォリオは表示できません</p>;
  }
  return render(layout, summary);
}

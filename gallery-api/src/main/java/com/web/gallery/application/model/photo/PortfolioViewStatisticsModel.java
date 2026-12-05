package com.web.gallery.application.model.photo;

import lombok.Builder;
import lombok.NonNull;
import lombok.Value;

/** ポートフォリオ公開ページの閲覧数の集計結果を受け渡すためのModelクラス */
@Value
@Builder
public class PortfolioViewStatisticsModel {
  /** ポートフォリオごとの閲覧数（閲覧数の多い順。上位のみ） */
  @NonNull private PortfolioViewCountModelList portfolioRanking;

  /** ポートフォリオ所有者のアカウントごとの閲覧数（閲覧数の多い順。上位のみ） */
  @NonNull private AccountViewCountModelList accountRanking;

  /**
   * アカウントごとのポートフォリオ別の閲覧数の内訳
   *
   * <p>{@link #accountRanking}と同じ順のアカウントごとに、閲覧数の多いポートフォリオから上位のみを並べる
   */
  @NonNull private PortfolioViewCountModelList accountPortfolioBreakdown;

  /** 閲覧者の国ごとの閲覧数（閲覧数の多い順。全件） */
  @NonNull private CountryViewCountModelList countryRanking;
}

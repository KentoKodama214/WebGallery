package com.web.gallery.application.repository.photo;

import com.web.gallery.application.model.photo.PortfolioViewLogModel;
import com.web.gallery.application.model.photo.PortfolioViewStatisticsModel;
import com.web.gallery.application.model.photo.ViewStatisticsGetModel;

/**
 * ポートフォリオ閲覧ログデータを永続化するRepositoryクラス
 *
 * @author Kento Kodama
 * @version 1.0.0
 * @since 1.0.0
 */
public interface PortfolioViewLogRepository {
  /**
   * 対象のポートフォリオが公開中の場合に限り、ポートフォリオ閲覧ログを保存する
   *
   * <p>下書き・存在しないポートフォリオの場合は何も保存しない
   *
   * @param portfolioViewLogModel {@link PortfolioViewLogModel}
   * @return 保存した場合、true
   */
  Boolean saveIfPublished(PortfolioViewLogModel portfolioViewLogModel);

  /**
   * 期間内のポートフォリオ閲覧ログを集計する（管理者用）
   *
   * <p>ポートフォリオごと・ポートフォリオ所有者のアカウントごと・アカウントごとのポートフォリオ別の内訳・閲覧者の国ごとの閲覧数を、 それぞれ閲覧数の多い順に取得する
   *
   * @param viewStatisticsGetModel {@link ViewStatisticsGetModel}
   * @return {@link PortfolioViewStatisticsModel}
   */
  PortfolioViewStatisticsModel getViewStatistics(ViewStatisticsGetModel viewStatisticsGetModel);
}

package com.web.gallery.application.repository.photo;

import com.web.gallery.application.model.photo.PortfolioViewLogModel;
import com.web.gallery.application.model.photo.PortfolioViewStatisticsModel;
import com.web.gallery.application.model.photo.ViewStatisticsGetModel;
import com.web.gallery.domain.model.common.AccessLogDedupWindowMinutes;
import com.web.gallery.domain.model.common.AccessLogRetentionDays;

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
   * <p>同じポートフォリオ・送信元ネットワーク（IPv4はアドレス、IPv6は/64）・閲覧者の記録が重複排除の時間幅内にある場合は記録しない（統計の水増し・ログ表の肥大化を防ぐ）
   *
   * @param portfolioViewLogModel {@link PortfolioViewLogModel}
   * @param dedupWindowMinutes 重複排除の時間幅（分）
   * @return 保存した場合、true（公開中でない場合、または重複排除の時間幅内に同じ記録がある場合はfalse）
   */
  Boolean saveIfPublished(
      PortfolioViewLogModel portfolioViewLogModel, AccessLogDedupWindowMinutes dedupWindowMinutes);

  /**
   * 保持期間を過ぎたポートフォリオ閲覧ログを削除する
   *
   * @param retentionDays 保持日数
   * @return 削除件数
   */
  Integer deleteExpired(AccessLogRetentionDays retentionDays);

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

package com.web.gallery.application.repository.photo;

import com.web.gallery.application.model.photo.PhotoViewLogModel;
import com.web.gallery.application.model.photo.PhotoViewStatisticsModel;
import com.web.gallery.application.model.photo.ViewStatisticsGetModel;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.common.AccessLogDedupWindowMinutes;
import com.web.gallery.domain.model.common.AccessLogRetentionDays;

/**
 * 写真詳細閲覧ログデータを永続化するRepositoryクラス
 *
 * @author Kento Kodama
 * @version 1.0.0
 * @since 1.0.0
 */
public interface PhotoViewLogRepository {
  /**
   * 写真詳細閲覧ログを保存する
   *
   * <p>同じ写真・送信元ネットワーク（IPv4はアドレス、IPv6は/64）・閲覧者の記録が重複排除の時間幅内にある場合は記録しない（統計の水増し・ログ表の肥大化を防ぐ）
   *
   * @param photoViewLogModel {@link PhotoViewLogModel}
   * @param dedupWindowMinutes 重複排除の時間幅（分）
   */
  void save(PhotoViewLogModel photoViewLogModel, AccessLogDedupWindowMinutes dedupWindowMinutes);

  /**
   * 保持期間を過ぎた写真詳細閲覧ログを削除する
   *
   * @param retentionDays 保持日数
   * @return 削除件数
   */
  Integer deleteExpired(AccessLogRetentionDays retentionDays);

  /**
   * 写真アカウント番号に該当する写真詳細閲覧ログを削除する
   *
   * @param photoAccountNo 写真アカウント番号
   */
  void deleteByPhotoAccountNo(AccountNo photoAccountNo);

  /**
   * 期間内の写真詳細閲覧ログを集計する（管理者用）
   *
   * <p>写真ごと・写真所有者のアカウントごと・アカウントごとの写真別の内訳・閲覧者の国ごとの閲覧数を、 それぞれ閲覧数の多い順に取得する
   *
   * @param viewStatisticsGetModel {@link ViewStatisticsGetModel}
   * @return {@link PhotoViewStatisticsModel}
   */
  PhotoViewStatisticsModel getViewStatistics(ViewStatisticsGetModel viewStatisticsGetModel);
}

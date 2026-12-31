package com.web.gallery.application.repository.photo;

import com.web.gallery.application.model.photo.PhotoListFilterLogModel;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.common.AccessLogDedupWindowMinutes;
import com.web.gallery.domain.model.common.AccessLogRetentionDays;

/**
 * 写真一覧絞り込みログデータを永続化するRepositoryクラス
 *
 * @author Kento Kodama
 * @version 1.0.0
 * @since 1.0.0
 */
public interface PhotoListFilterLogRepository {
  /**
   * 写真一覧絞り込みログを保存する
   *
   * <p>同じギャラリー・絞り込み条件・送信元IP・閲覧者の記録が重複排除の時間幅内にある場合は記録しない（統計の水増し・ログ表の肥大化を防ぐ）
   *
   * @param photoListFilterLogModel {@link PhotoListFilterLogModel}
   * @param dedupWindowMinutes 重複排除の時間幅（分）
   */
  void save(
      PhotoListFilterLogModel photoListFilterLogModel,
      AccessLogDedupWindowMinutes dedupWindowMinutes);

  /**
   * 保持期間を過ぎた写真一覧絞り込みログを削除する
   *
   * @param retentionDays 保持日数
   * @return 削除件数
   */
  Integer deleteExpired(AccessLogRetentionDays retentionDays);

  /**
   * 写真アカウント番号に該当する写真一覧絞り込みログを削除する
   *
   * @param photoAccountNo 写真アカウント番号
   */
  void deleteByPhotoAccountNo(AccountNo photoAccountNo);
}

package com.web.gallery.application.repository.photo;

import com.web.gallery.application.model.photo.PhotoViewLogModel;
import com.web.gallery.application.model.photo.PhotoViewStatisticsModel;
import com.web.gallery.application.model.photo.ViewStatisticsGetModel;
import com.web.gallery.domain.model.account.AccountNo;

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
   * @param photoViewLogModel {@link PhotoViewLogModel}
   */
  void save(PhotoViewLogModel photoViewLogModel);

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

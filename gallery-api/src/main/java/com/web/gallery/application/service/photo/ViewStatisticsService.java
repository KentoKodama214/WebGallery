package com.web.gallery.application.service.photo;

import com.web.gallery.application.model.photo.PhotoViewStatisticsModel;
import com.web.gallery.application.model.photo.PortfolioViewStatisticsModel;
import com.web.gallery.application.model.photo.ViewStatisticsGetModel;

/** 管理者用アクセス解析（写真詳細・ポートフォリオ公開ページの閲覧数の集計）に関するビジネスロジックを扱うServiceクラス */
public interface ViewStatisticsService {
  /**
   * 期間内の写真詳細の閲覧数を集計する
   *
   * @param viewStatisticsGetModel {@link ViewStatisticsGetModel}
   * @return {@link PhotoViewStatisticsModel}
   */
  PhotoViewStatisticsModel getPhotoViewStatistics(ViewStatisticsGetModel viewStatisticsGetModel);

  /**
   * 期間内のポートフォリオ公開ページの閲覧数を集計する
   *
   * @param viewStatisticsGetModel {@link ViewStatisticsGetModel}
   * @return {@link PortfolioViewStatisticsModel}
   */
  PortfolioViewStatisticsModel getPortfolioViewStatistics(
      ViewStatisticsGetModel viewStatisticsGetModel);
}

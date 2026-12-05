package com.web.gallery.application.service.impl.photo;

import com.web.gallery.application.model.photo.PhotoViewStatisticsModel;
import com.web.gallery.application.model.photo.PortfolioViewStatisticsModel;
import com.web.gallery.application.model.photo.ViewStatisticsGetModel;
import com.web.gallery.application.repository.photo.PhotoViewLogRepository;
import com.web.gallery.application.repository.photo.PortfolioViewLogRepository;
import com.web.gallery.application.service.photo.ViewStatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 管理者用アクセス解析（写真詳細・ポートフォリオ公開ページの閲覧数の集計）に関するビジネスロジックを扱うServiceの実装クラス */
@Service
@RequiredArgsConstructor
public class ViewStatisticsServiceImpl implements ViewStatisticsService {

  private final PhotoViewLogRepository photoViewLogRepository;
  private final PortfolioViewLogRepository portfolioViewLogRepository;

  /**
   * 期間内の写真詳細の閲覧数を集計する
   *
   * @param viewStatisticsGetModel {@link ViewStatisticsGetModel}
   * @return {@link PhotoViewStatisticsModel}
   */
  @Override
  @Transactional(readOnly = true)
  public PhotoViewStatisticsModel getPhotoViewStatistics(
      ViewStatisticsGetModel viewStatisticsGetModel) {
    return photoViewLogRepository.getViewStatistics(viewStatisticsGetModel);
  }

  /**
   * 期間内のポートフォリオ公開ページの閲覧数を集計する
   *
   * @param viewStatisticsGetModel {@link ViewStatisticsGetModel}
   * @return {@link PortfolioViewStatisticsModel}
   */
  @Override
  @Transactional(readOnly = true)
  public PortfolioViewStatisticsModel getPortfolioViewStatistics(
      ViewStatisticsGetModel viewStatisticsGetModel) {
    return portfolioViewLogRepository.getViewStatistics(viewStatisticsGetModel);
  }
}

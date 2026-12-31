package com.web.gallery.application.service.impl.photo;

import com.web.gallery.application.config.AccessLogConfig;
import com.web.gallery.application.model.photo.PhotoViewStatisticsModel;
import com.web.gallery.application.model.photo.PortfolioViewStatisticsModel;
import com.web.gallery.application.model.photo.ViewStatisticsGetModel;
import com.web.gallery.application.repository.photo.PhotoListFilterLogRepository;
import com.web.gallery.application.repository.photo.PhotoViewLogRepository;
import com.web.gallery.application.repository.photo.PortfolioViewLogRepository;
import com.web.gallery.application.service.photo.ViewStatisticsService;
import com.web.gallery.domain.model.common.AccessLogRetentionDays;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 管理者用アクセス解析（写真詳細・ポートフォリオ公開ページの閲覧数の集計）に関するビジネスロジックを扱うServiceの実装クラス */
@Slf4j
@Service
@RequiredArgsConstructor
public class ViewStatisticsServiceImpl implements ViewStatisticsService {

  private final PhotoViewLogRepository photoViewLogRepository;
  private final PortfolioViewLogRepository portfolioViewLogRepository;
  private final PhotoListFilterLogRepository photoListFilterLogRepository;
  private final AccessLogConfig accessLogConfig;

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

  /** 保持期間を過ぎた閲覧ログ・写真一覧の絞り込みログを削除する */
  @Override
  @Transactional
  public void purgeExpiredAccessLogs() {
    AccessLogRetentionDays retentionDays =
        new AccessLogRetentionDays(accessLogConfig.getRetentionDays());
    Integer photoViewLogCount = photoViewLogRepository.deleteExpired(retentionDays);
    Integer portfolioViewLogCount = portfolioViewLogRepository.deleteExpired(retentionDays);
    Integer photoListFilterLogCount = photoListFilterLogRepository.deleteExpired(retentionDays);
    log.info(
        "Purged expired access logs. (retentionDays: {}, photoViewLog: {}, portfolioViewLog: {},"
            + " photoListFilterLog: {})",
        retentionDays.value(),
        photoViewLogCount,
        portfolioViewLogCount,
        photoListFilterLogCount);
  }
}

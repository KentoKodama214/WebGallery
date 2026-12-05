package com.web.gallery.infrastructure.persistence.repository.photo;

import com.web.gallery.application.model.photo.PortfolioViewLogModel;
import com.web.gallery.application.repository.photo.PortfolioViewLogRepository;
import com.web.gallery.infrastructure.persistence.entity.photo.PortfolioViewLog;
import com.web.gallery.infrastructure.persistence.mapper.photo.PortfolioViewLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/**
 * ポートフォリオ閲覧ログデータを永続化するRepositoryの実装クラス
 *
 * @author Kento Kodama
 * @version 1.0.0
 * @since 1.0.0
 */
@Repository
@RequiredArgsConstructor
public class PortfolioViewLogRepositoryImpl implements PortfolioViewLogRepository {
  private final PortfolioViewLogMapper portfolioViewLogMapper;

  @Override
  public Boolean saveIfPublished(PortfolioViewLogModel portfolioViewLogModel) {
    return portfolioViewLogMapper.insertIfPublished(PortfolioViewLog.from(portfolioViewLogModel))
        > 0;
  }
}

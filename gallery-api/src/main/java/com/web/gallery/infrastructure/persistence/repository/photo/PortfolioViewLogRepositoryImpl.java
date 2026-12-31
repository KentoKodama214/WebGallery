package com.web.gallery.infrastructure.persistence.repository.photo;

import com.web.gallery.application.model.photo.AccountViewCountModel;
import com.web.gallery.application.model.photo.AccountViewCountModelList;
import com.web.gallery.application.model.photo.CountryViewCountModel;
import com.web.gallery.application.model.photo.CountryViewCountModelList;
import com.web.gallery.application.model.photo.PortfolioViewCountModel;
import com.web.gallery.application.model.photo.PortfolioViewCountModelList;
import com.web.gallery.application.model.photo.PortfolioViewLogModel;
import com.web.gallery.application.model.photo.PortfolioViewStatisticsModel;
import com.web.gallery.application.model.photo.ViewStatisticsGetModel;
import com.web.gallery.application.repository.photo.PortfolioViewLogRepository;
import com.web.gallery.domain.model.account.AccountId;
import com.web.gallery.domain.model.account.AccountName;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.common.AccessLogDedupWindowMinutes;
import com.web.gallery.domain.model.common.AccessLogRetentionDays;
import com.web.gallery.domain.model.common.Country;
import com.web.gallery.domain.model.photo.PortfolioNo;
import com.web.gallery.domain.model.photo.PortfolioTheme;
import com.web.gallery.domain.model.photo.ViewCount;
import com.web.gallery.infrastructure.persistence.dto.photo.AccountViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.CountryViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.PortfolioViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.ViewStatisticsGetDto;
import com.web.gallery.infrastructure.persistence.entity.photo.PortfolioViewLog;
import com.web.gallery.infrastructure.persistence.mapper.photo.PortfolioViewLogMapper;
import java.util.List;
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

  /**
   * {@inheritDoc}
   *
   * <p>重複排除の判定とINSERTの間に同じ記録が割り込まないよう、アドバイザリロックで直列化してから登録する
   */
  @Override
  public Boolean saveIfPublished(
      PortfolioViewLogModel portfolioViewLogModel, AccessLogDedupWindowMinutes dedupWindowMinutes) {
    PortfolioViewLog portfolioViewLog = PortfolioViewLog.from(portfolioViewLogModel);
    portfolioViewLogMapper.lockForDedup(
        "portfolio_view_log:"
            + portfolioViewLog.getPortfolioAccountNo()
            + ":"
            + portfolioViewLog.getPortfolioNo()
            + ":"
            + portfolioViewLog.getIpAddress()
            + ":"
            + portfolioViewLog.getAccountNo());
    return portfolioViewLogMapper.insertIfPublished(portfolioViewLog, dedupWindowMinutes.value())
        > 0;
  }

  @Override
  public Integer deleteExpired(AccessLogRetentionDays retentionDays) {
    return portfolioViewLogMapper.deleteExpired(retentionDays.value());
  }

  /**
   * {@inheritDoc}
   *
   * <p>4つの集計をそれぞれ別のSQLで取得する
   */
  @Override
  public PortfolioViewStatisticsModel getViewStatistics(
      ViewStatisticsGetModel viewStatisticsGetModel) {
    ViewStatisticsGetDto dto = ViewStatisticsGetDto.from(viewStatisticsGetModel);
    return PortfolioViewStatisticsModel.builder()
        .portfolioRanking(
            toPortfolioViewCountModelList(portfolioViewLogMapper.selectPortfolioRanking(dto)))
        .accountRanking(
            AccountViewCountModelList.of(
                portfolioViewLogMapper.selectAccountRanking(dto).stream()
                    .map(this::toAccountViewCountModel)
                    .toList()))
        .accountPortfolioBreakdown(
            toPortfolioViewCountModelList(
                portfolioViewLogMapper.selectAccountPortfolioBreakdown(dto)))
        .countryRanking(
            CountryViewCountModelList.of(
                portfolioViewLogMapper.selectCountryRanking(dto).stream()
                    .map(this::toCountryViewCountModel)
                    .toList()))
        .build();
  }

  /**
   * PortfolioViewCountDtoのリストからPortfolioViewCountModelListを生成する
   *
   * @param dtoList {@link PortfolioViewCountDto}のリスト
   * @return {@link PortfolioViewCountModelList}
   */
  private PortfolioViewCountModelList toPortfolioViewCountModelList(
      List<PortfolioViewCountDto> dtoList) {
    return PortfolioViewCountModelList.of(
        dtoList.stream().map(this::toPortfolioViewCountModel).toList());
  }

  /**
   * PortfolioViewCountDtoからPortfolioViewCountModelを生成する
   *
   * @param dto {@link PortfolioViewCountDto}
   * @return {@link PortfolioViewCountModel}
   */
  private PortfolioViewCountModel toPortfolioViewCountModel(PortfolioViewCountDto dto) {
    return PortfolioViewCountModel.builder()
        .accountNo(new AccountNo(dto.getAccountNo()))
        .accountId(new AccountId(dto.getAccountId()))
        .accountName(new AccountName(dto.getAccountName()))
        .portfolioNo(new PortfolioNo(dto.getPortfolioNo()))
        .portfolioTheme(new PortfolioTheme(dto.getPortfolioTheme()))
        .viewCount(new ViewCount(dto.getViewCount()))
        .build();
  }

  /**
   * AccountViewCountDtoからAccountViewCountModelを生成する
   *
   * @param dto {@link AccountViewCountDto}
   * @return {@link AccountViewCountModel}
   */
  private AccountViewCountModel toAccountViewCountModel(AccountViewCountDto dto) {
    return AccountViewCountModel.builder()
        .accountNo(new AccountNo(dto.getAccountNo()))
        .accountId(new AccountId(dto.getAccountId()))
        .accountName(new AccountName(dto.getAccountName()))
        .viewCount(new ViewCount(dto.getViewCount()))
        .build();
  }

  /**
   * CountryViewCountDtoからCountryViewCountModelを生成する
   *
   * @param dto {@link CountryViewCountDto}
   * @return {@link CountryViewCountModel}
   */
  private CountryViewCountModel toCountryViewCountModel(CountryViewCountDto dto) {
    return CountryViewCountModel.builder()
        .country(new Country(dto.getCountry()))
        .viewCount(new ViewCount(dto.getViewCount()))
        .build();
  }
}

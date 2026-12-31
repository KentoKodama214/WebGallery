package com.web.gallery.infrastructure.persistence.repository.photo;

import com.web.gallery.application.model.photo.AccountViewCountModel;
import com.web.gallery.application.model.photo.AccountViewCountModelList;
import com.web.gallery.application.model.photo.CountryViewCountModel;
import com.web.gallery.application.model.photo.CountryViewCountModelList;
import com.web.gallery.application.model.photo.PhotoViewCountModel;
import com.web.gallery.application.model.photo.PhotoViewCountModelList;
import com.web.gallery.application.model.photo.PhotoViewLogModel;
import com.web.gallery.application.model.photo.PhotoViewStatisticsModel;
import com.web.gallery.application.model.photo.ViewStatisticsGetModel;
import com.web.gallery.application.repository.photo.PhotoViewLogRepository;
import com.web.gallery.domain.model.account.AccountId;
import com.web.gallery.domain.model.account.AccountName;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.common.AccessLogDedupWindowMinutes;
import com.web.gallery.domain.model.common.AccessLogRetentionDays;
import com.web.gallery.domain.model.common.Country;
import com.web.gallery.domain.model.photo.PhotoJapaneseTitle;
import com.web.gallery.domain.model.photo.PhotoNo;
import com.web.gallery.domain.model.photo.ViewCount;
import com.web.gallery.infrastructure.persistence.dto.photo.AccountViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.CountryViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.PhotoViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.ViewStatisticsGetDto;
import com.web.gallery.infrastructure.persistence.entity.photo.PhotoViewLog;
import com.web.gallery.infrastructure.persistence.entity.photo.PhotoViewLogCondition;
import com.web.gallery.infrastructure.persistence.mapper.photo.PhotoViewLogMapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 写真詳細閲覧ログデータを永続化するRepositoryの実装クラス
 *
 * @author Kento Kodama
 * @version 1.0.0
 * @since 1.0.0
 */
@Repository
@RequiredArgsConstructor
public class PhotoViewLogRepositoryImpl implements PhotoViewLogRepository {
  private final PhotoViewLogMapper photoViewLogMapper;

  /**
   * {@inheritDoc}
   *
   * <p>呼び出し元（写真詳細取得）は{@code readOnly = true}のトランザクションで実行されるため、
   * REQUIRES_NEWで独立した書き込みトランザクションとして保存する。 重複排除の判定とINSERTの間に同じ記録が割り込まないよう、アドバイザリロックで直列化してから登録する
   */
  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void save(
      PhotoViewLogModel photoViewLogModel, AccessLogDedupWindowMinutes dedupWindowMinutes) {
    PhotoViewLog photoViewLog = PhotoViewLog.from(photoViewLogModel);
    photoViewLogMapper.lockForDedup(
        "photo_view_log:"
            + photoViewLog.getPhotoAccountNo()
            + ":"
            + photoViewLog.getPhotoNo()
            + ":"
            + photoViewLog.getIpNetwork()
            + ":"
            + photoViewLog.getAccountNo());
    photoViewLogMapper.insert(photoViewLog, dedupWindowMinutes.value());
  }

  @Override
  public Integer deleteExpired(AccessLogRetentionDays retentionDays) {
    return photoViewLogMapper.deleteExpired(retentionDays.value());
  }

  @Override
  public void deleteByPhotoAccountNo(AccountNo photoAccountNo) {
    photoViewLogMapper.delete(PhotoViewLogCondition.byPhotoAccountNo(photoAccountNo.value()));
  }

  /**
   * {@inheritDoc}
   *
   * <p>4つの集計をそれぞれ別のSQLで取得する
   */
  @Override
  public PhotoViewStatisticsModel getViewStatistics(ViewStatisticsGetModel viewStatisticsGetModel) {
    ViewStatisticsGetDto dto = ViewStatisticsGetDto.from(viewStatisticsGetModel);
    return PhotoViewStatisticsModel.builder()
        .photoRanking(toPhotoViewCountModelList(photoViewLogMapper.selectPhotoRanking(dto)))
        .accountRanking(
            AccountViewCountModelList.of(
                photoViewLogMapper.selectAccountRanking(dto).stream()
                    .map(this::toAccountViewCountModel)
                    .toList()))
        .accountPhotoBreakdown(
            toPhotoViewCountModelList(photoViewLogMapper.selectAccountPhotoBreakdown(dto)))
        .countryRanking(
            CountryViewCountModelList.of(
                photoViewLogMapper.selectCountryRanking(dto).stream()
                    .map(this::toCountryViewCountModel)
                    .toList()))
        .build();
  }

  /**
   * PhotoViewCountDtoのリストからPhotoViewCountModelListを生成する
   *
   * @param dtoList {@link PhotoViewCountDto}のリスト
   * @return {@link PhotoViewCountModelList}
   */
  private PhotoViewCountModelList toPhotoViewCountModelList(List<PhotoViewCountDto> dtoList) {
    return PhotoViewCountModelList.of(dtoList.stream().map(this::toPhotoViewCountModel).toList());
  }

  /**
   * PhotoViewCountDtoからPhotoViewCountModelを生成する
   *
   * @param dto {@link PhotoViewCountDto}
   * @return {@link PhotoViewCountModel}
   */
  private PhotoViewCountModel toPhotoViewCountModel(PhotoViewCountDto dto) {
    return PhotoViewCountModel.builder()
        .accountNo(new AccountNo(dto.getAccountNo()))
        .accountId(new AccountId(dto.getAccountId()))
        .accountName(new AccountName(dto.getAccountName()))
        .photoNo(new PhotoNo(dto.getPhotoNo()))
        .photoJapaneseTitle(new PhotoJapaneseTitle(dto.getPhotoJapaneseTitle()))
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

package com.web.gallery.infrastructure.persistence.dto.photo;

import com.web.gallery.application.model.photo.ViewStatisticsGetModel;
import com.web.gallery.domain.constant.Consts;
import java.time.OffsetDateTime;
import lombok.Data;

/** 閲覧ログの集計（管理者用アクセス解析）のパラメータDtoクラス */
@Data
public class ViewStatisticsGetDto {
  /** 集計期間の開始日時（この日時を含む） */
  private OffsetDateTime fromDateTime;

  /** 集計期間の終了日時（この日時を含まない） */
  private OffsetDateTime toDateTime;

  /** 各ランキング（閲覧対象ごと、アカウントごと）の取得件数上限 */
  private Integer rankingLimit;

  /** アカウントごとの内訳で、アカウントごとに取得する閲覧対象の件数上限 */
  private Integer breakdownItemLimit;

  /**
   * ViewStatisticsGetModelからViewStatisticsGetDtoを生成する
   *
   * <p>取得件数の上限には{@link Consts#VIEW_STATISTICS_RANKING_LIMIT}・{@link
   * Consts#VIEW_STATISTICS_BREAKDOWN_ITEM_LIMIT}を設定する
   *
   * @param model {@link ViewStatisticsGetModel}
   * @return {@link ViewStatisticsGetDto}
   */
  public static ViewStatisticsGetDto from(ViewStatisticsGetModel model) {
    ViewStatisticsGetDto dto = new ViewStatisticsGetDto();
    dto.setFromDateTime(model.getFromDateTime());
    dto.setToDateTime(model.getToDateTime());
    dto.setRankingLimit(Consts.VIEW_STATISTICS_RANKING_LIMIT);
    dto.setBreakdownItemLimit(Consts.VIEW_STATISTICS_BREAKDOWN_ITEM_LIMIT);
    return dto;
  }
}

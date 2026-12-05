package com.web.gallery.presentation.response.photo;

import com.web.gallery.application.model.photo.PhotoViewStatisticsModel;
import com.web.gallery.application.model.photo.PortfolioViewStatisticsModel;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.Builder;
import lombok.Data;

/**
 * 管理者用アクセス解析のレスポンスパラメータを保持するクラス
 *
 * <p>写真詳細・ポートフォリオ公開ページのいずれの集計でも同じ形で返す（閲覧対象は「item」として扱う）
 */
@Schema(description = "管理者用アクセス解析レスポンス")
@Data
@Builder
public class ViewStatisticsGetResponse {
  /** 閲覧対象ごとの閲覧数（閲覧数の多い順。上位のみ） */
  @Schema(description = "閲覧対象（写真・ポートフォリオ）ごとの閲覧数（閲覧数の多い順。上位100件まで）")
  private List<ItemViewCountResponse> itemRanking;

  /** 所有者アカウントごとの閲覧数（閲覧数の多い順。上位のみ） */
  @Schema(description = "所有者アカウントごとの閲覧数（閲覧数の多い順。上位100件まで）")
  private List<AccountViewCountResponse> accountRanking;

  /** アカウントごとの閲覧対象別の閲覧数の内訳 */
  @Schema(description = "アカウントごとの閲覧対象別の閲覧数の内訳（accountRankingと同じ順のアカウントごとに、閲覧数の多い閲覧対象から5件まで）")
  private List<ItemViewCountResponse> accountItemBreakdown;

  /** 閲覧者の国ごとの閲覧数（閲覧数の多い順。全件） */
  @Schema(description = "閲覧者の国ごとの閲覧数（閲覧数の多い順。全件）")
  private List<CountryViewCountResponse> countryRanking;

  /**
   * PhotoViewStatisticsModelからViewStatisticsGetResponseを生成する
   *
   * @param model {@link PhotoViewStatisticsModel}
   * @return {@link ViewStatisticsGetResponse}
   */
  public static ViewStatisticsGetResponse from(PhotoViewStatisticsModel model) {
    return ViewStatisticsGetResponse.builder()
        .itemRanking(model.getPhotoRanking().stream().map(ItemViewCountResponse::from).toList())
        .accountRanking(
            model.getAccountRanking().stream().map(AccountViewCountResponse::from).toList())
        .accountItemBreakdown(
            model.getAccountPhotoBreakdown().stream().map(ItemViewCountResponse::from).toList())
        .countryRanking(
            model.getCountryRanking().stream().map(CountryViewCountResponse::from).toList())
        .build();
  }

  /**
   * PortfolioViewStatisticsModelからViewStatisticsGetResponseを生成する
   *
   * @param model {@link PortfolioViewStatisticsModel}
   * @return {@link ViewStatisticsGetResponse}
   */
  public static ViewStatisticsGetResponse from(PortfolioViewStatisticsModel model) {
    return ViewStatisticsGetResponse.builder()
        .itemRanking(model.getPortfolioRanking().stream().map(ItemViewCountResponse::from).toList())
        .accountRanking(
            model.getAccountRanking().stream().map(AccountViewCountResponse::from).toList())
        .accountItemBreakdown(
            model.getAccountPortfolioBreakdown().stream().map(ItemViewCountResponse::from).toList())
        .countryRanking(
            model.getCountryRanking().stream().map(CountryViewCountResponse::from).toList())
        .build();
  }
}

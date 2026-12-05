package com.web.gallery.presentation.response.photo;

import com.web.gallery.application.model.photo.CountryViewCountModel;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/** 閲覧者の国ごとの閲覧数の1件分のレスポンスパラメータを保持するクラス */
@Schema(description = "国ごとの閲覧数レスポンス")
@Data
@Builder
public class CountryViewCountResponse {
  /** 国（ISO 3166-1 alpha-2コード。IPアドレスから解決できなかった場合は空文字） */
  @Schema(description = "国（ISO 3166-1 alpha-2コード。解決できなかった場合は空文字）", example = "JP")
  private String country;

  /** 閲覧数 */
  @Schema(description = "閲覧数", example = "10")
  private Long viewCount;

  /**
   * CountryViewCountModelからCountryViewCountResponseを生成する
   *
   * @param model {@link CountryViewCountModel}
   * @return {@link CountryViewCountResponse}
   */
  public static CountryViewCountResponse from(CountryViewCountModel model) {
    return CountryViewCountResponse.builder()
        .country(model.getCountry().value())
        .viewCount(model.getViewCount().value())
        .build();
  }
}

package com.web.gallery.presentation.response.photo;

import com.web.gallery.application.model.photo.PhotoViewCountModel;
import com.web.gallery.application.model.photo.PortfolioViewCountModel;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/** 閲覧対象（写真・ポートフォリオ）ごとの閲覧数の1件分のレスポンスパラメータを保持するクラス */
@Schema(description = "閲覧対象ごとの閲覧数レスポンス")
@Data
@Builder
public class ItemViewCountResponse {
  /** 所有者のアカウント番号 */
  @Schema(description = "所有者のアカウント番号", example = "1")
  private Long accountNo;

  /** 所有者のアカウントID */
  @Schema(description = "所有者のアカウントID")
  private String accountId;

  /** 所有者のアカウント名 */
  @Schema(description = "所有者のアカウント名")
  private String accountName;

  /** 閲覧対象の番号（写真番号・ポートフォリオ番号） */
  @Schema(description = "閲覧対象の番号（写真番号・ポートフォリオ番号）", example = "1")
  private Long itemNo;

  /** 閲覧対象の名称（写真タイトル日本語名・ポートフォリオのテーマ） */
  @Schema(description = "閲覧対象の名称（写真タイトル日本語名・ポートフォリオのテーマ）")
  private String itemTitle;

  /** 閲覧数 */
  @Schema(description = "閲覧数", example = "10")
  private Long viewCount;

  /**
   * PhotoViewCountModelからItemViewCountResponseを生成する
   *
   * @param model {@link PhotoViewCountModel}
   * @return {@link ItemViewCountResponse}
   */
  public static ItemViewCountResponse from(PhotoViewCountModel model) {
    return ItemViewCountResponse.builder()
        .accountNo(model.getAccountNo().value())
        .accountId(model.getAccountId().value())
        .accountName(model.getAccountName().value())
        .itemNo(model.getPhotoNo().value())
        .itemTitle(model.getPhotoJapaneseTitle().value())
        .viewCount(model.getViewCount().value())
        .build();
  }

  /**
   * PortfolioViewCountModelからItemViewCountResponseを生成する
   *
   * @param model {@link PortfolioViewCountModel}
   * @return {@link ItemViewCountResponse}
   */
  public static ItemViewCountResponse from(PortfolioViewCountModel model) {
    return ItemViewCountResponse.builder()
        .accountNo(model.getAccountNo().value())
        .accountId(model.getAccountId().value())
        .accountName(model.getAccountName().value())
        .itemNo(model.getPortfolioNo().value())
        .itemTitle(model.getPortfolioTheme().value())
        .viewCount(model.getViewCount().value())
        .build();
  }
}

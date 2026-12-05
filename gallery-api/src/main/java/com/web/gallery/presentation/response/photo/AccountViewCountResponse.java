package com.web.gallery.presentation.response.photo;

import com.web.gallery.application.model.photo.AccountViewCountModel;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/** 所有者アカウントごとの閲覧数の1件分のレスポンスパラメータを保持するクラス */
@Schema(description = "アカウントごとの閲覧数レスポンス")
@Data
@Builder
public class AccountViewCountResponse {
  /** 所有者のアカウント番号 */
  @Schema(description = "所有者のアカウント番号", example = "1")
  private Long accountNo;

  /** 所有者のアカウントID */
  @Schema(description = "所有者のアカウントID")
  private String accountId;

  /** 所有者のアカウント名 */
  @Schema(description = "所有者のアカウント名")
  private String accountName;

  /** 閲覧数 */
  @Schema(description = "閲覧数", example = "10")
  private Long viewCount;

  /**
   * AccountViewCountModelからAccountViewCountResponseを生成する
   *
   * @param model {@link AccountViewCountModel}
   * @return {@link AccountViewCountResponse}
   */
  public static AccountViewCountResponse from(AccountViewCountModel model) {
    return AccountViewCountResponse.builder()
        .accountNo(model.getAccountNo().value())
        .accountId(model.getAccountId().value())
        .accountName(model.getAccountName().value())
        .viewCount(model.getViewCount().value())
        .build();
  }
}

package com.web.gallery.presentation.request.account;

import com.web.gallery.domain.enumeration.ReauthenticationOperationEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 本人確認オプション発行時のリクエストパラメータを保持するクラス */
@Schema(description = "本人確認オプション発行リクエスト")
@Data
public class ReauthenticationOptionsRequest {
  /**
   * 本人確認の対象操作
   *
   * <p>{@link ReauthenticationOperationEnum}（{@code none}は指定できない）。発行したチャレンジは、ここで指定した操作の本人確認にしか使えない
   */
  @Schema(
      description = "本人確認の対象操作",
      example = "passkey_deletion",
      allowableValues = {
        "passkey_registration",
        "passkey_deletion",
        "account_deletion",
        "recovery_code_regeneration"
      })
  @NotNull(message = "{validation.common.notBlank}")
  private ReauthenticationOperationEnum operation;
}

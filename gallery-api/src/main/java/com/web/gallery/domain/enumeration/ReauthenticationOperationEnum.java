package com.web.gallery.domain.enumeration;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Arrays;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 本人確認（再認証）の対象となる重要操作を管理するEnumクラス
 *
 * <p>本人確認用のチャレンジは発行時に対象操作を指定し、使用時に照合する。ある操作のために署名した認証レスポンスを、 別の重要操作へ流用させないため
 */
@Schema(description = "本人確認の対象操作区分")
@Getter
@AllArgsConstructor
public enum ReauthenticationOperationEnum {
  /** 本人確認用以外のチャレンジ（DB保存用の既定値。クライアントからは指定できない） */
  @JsonProperty("none")
  NONE("none"),
  /** パスキーの登録 */
  @JsonProperty("passkey_registration")
  PASSKEY_REGISTRATION("passkey_registration"),
  /** パスキーの削除 */
  @JsonProperty("passkey_deletion")
  PASSKEY_DELETION("passkey_deletion"),
  /** 退会 */
  @JsonProperty("account_deletion")
  ACCOUNT_DELETION("account_deletion"),
  /** リカバリーコードの再発行 */
  @JsonProperty("recovery_code_regeneration")
  RECOVERY_CODE_REGENERATION("recovery_code_regeneration");

  /** DBに保持する値 */
  private final String dbValue;

  /**
   * 名称からEnumを取得する
   *
   * <p>操作を取り違えたチャレンジを受け付けないよう、既定値へは倒さず該当しなければnullを返す
   *
   * @param value 値
   * @return {@link ReauthenticationOperationEnum}、該当しない場合はnull
   */
  @JsonCreator
  public static ReauthenticationOperationEnum getOrNull(String value) {
    return Arrays.stream(ReauthenticationOperationEnum.values())
        .filter(e -> e.getDbValue().equals(value) || e.name().equals(value))
        .findFirst()
        .orElse(null);
  }
}

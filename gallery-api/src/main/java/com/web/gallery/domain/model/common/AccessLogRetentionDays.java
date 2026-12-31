package com.web.gallery.domain.model.common;

import java.io.Serializable;

/**
 * 閲覧ログ・写真一覧の絞り込みログの保持日数の値オブジェクト
 *
 * @param value 保持日数
 */
public record AccessLogRetentionDays(Integer value) implements Serializable {

  /**
   * コンパクトコンストラクタ
   *
   * @throws IllegalArgumentException nullまたは1未満の場合
   */
  public AccessLogRetentionDays {
    if (value == null) {
      throw new IllegalArgumentException("保持日数はnullにできません");
    }
    if (value < 1) {
      throw new IllegalArgumentException("保持日数は1以上である必要があります");
    }
  }
}

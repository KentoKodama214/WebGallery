package com.web.gallery.domain.model.auth;

import java.io.Serializable;

/**
 * リカバリーコードNoの値オブジェクト
 *
 * @param value リカバリーコードNo
 */
public record RecoveryCodeNo(Long value) implements Serializable {

  /**
   * コンパクトコンストラクタ
   *
   * @throws IllegalArgumentException nullの場合
   */
  public RecoveryCodeNo {
    if (value == null) {
      throw new IllegalArgumentException("リカバリーコードNoはnullにできません");
    }
  }
}

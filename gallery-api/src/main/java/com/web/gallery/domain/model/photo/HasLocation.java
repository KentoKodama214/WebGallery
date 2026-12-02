package com.web.gallery.domain.model.photo;

import java.io.Serializable;

/**
 * 撮影場所登録有無の値オブジェクト
 *
 * @param value 写真に撮影場所（緯度・経度）が登録されているならtrue
 */
public record HasLocation(Boolean value) implements Serializable {

  /**
   * コンパクトコンストラクタ
   *
   * @throws IllegalArgumentException nullの場合
   */
  public HasLocation {
    if (value == null) {
      throw new IllegalArgumentException("撮影場所登録有無はnullにできません");
    }
  }
}

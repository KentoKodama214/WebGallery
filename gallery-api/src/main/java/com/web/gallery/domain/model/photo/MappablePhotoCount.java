package com.web.gallery.domain.model.photo;

import java.io.Serializable;

/**
 * 地図に表示できる写真の枚数の値オブジェクト
 *
 * <p>地図に表示できる写真は、撮影場所（緯度・経度）が登録され、かつ位置情報を公開している写真
 *
 * @param value 地図に表示できる写真の枚数
 */
public record MappablePhotoCount(Integer value) implements Serializable {

  /**
   * コンパクトコンストラクタ
   *
   * @throws IllegalArgumentException nullまたは負の値の場合
   */
  public MappablePhotoCount {
    if (value == null) {
      throw new IllegalArgumentException("地図に表示できる写真の枚数はnullにできません");
    }
    if (value < 0) {
      throw new IllegalArgumentException("地図に表示できる写真の枚数は0以上である必要があります");
    }
  }
}

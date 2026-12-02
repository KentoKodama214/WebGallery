package com.web.gallery.domain.service;

import com.web.gallery.domain.model.photo.MappablePhotoCount;
import com.web.gallery.domain.model.photo.PhotoCount;
import com.web.gallery.domain.model.photo.TemplateSettings;
import org.springframework.stereotype.Component;

/**
 * 地図型テンプレートの設定に関するビジネスルールを判定するドメインサービス
 *
 * <p>地図型は、写真に登録された撮影場所（緯度・経度）をもとに日本地図上にピンを立て、ピンを選ぶと写真を見せる。
 * ポートフォリオ単位の設定・写真単位の設定はいずれも持たない。撮影場所が未登録の写真・位置情報を非公開にしている写真は地図に表示しないため、 地図に表示できる写真が1枚以上ある場合だけ公開できる
 */
@Component
public class MapTemplateSettingsPolicy {

  /**
   * ポートフォリオ単位の設定が妥当かどうかを判定する
   *
   * <p>地図型はポートフォリオ単位の設定を持たないため、項目が1つもない場合のみ妥当とする
   *
   * @param templateSettings ポートフォリオ単位の設定
   * @return 妥当な場合、true
   */
  public Boolean isValidTemplateSettings(TemplateSettings templateSettings) {
    return templateSettings.isEmpty();
  }

  /**
   * 写真単位の設定が妥当かどうかを判定する
   *
   * <p>地図型は写真単位の設定を持たないため、空の場合だけを妥当とする
   *
   * @param photoSettings 写真単位の設定
   * @return 妥当な場合、true
   */
  public Boolean isValidPhotoSettings(TemplateSettings photoSettings) {
    return photoSettings.isEmpty();
  }

  /**
   * ポートフォリオ単位の設定と写真枚数から、公開できる状態かどうかを判定する
   *
   * <p>地図に表示できる写真の有無は{@link #isPublishableMappablePhotoCount(MappablePhotoCount)}で別途判定する
   *
   * @param templateSettings ポートフォリオ単位の設定
   * @param photoCount ポートフォリオに設定した写真の枚数
   * @return 写真が1枚以上設定されている場合、true
   */
  public Boolean isPublishable(TemplateSettings templateSettings, PhotoCount photoCount) {
    return photoCount.value() > 0;
  }

  /**
   * 写真単位の設定が、公開できる状態かどうかを判定する
   *
   * @param photoSettings 写真単位の設定
   * @return 常にtrue（写真単位の設定を持たないため）
   */
  public Boolean isPublishablePhotoSettings(TemplateSettings photoSettings) {
    return true;
  }

  /**
   * 地図に表示できる写真の枚数から、公開できる状態かどうかを判定する
   *
   * @param mappablePhotoCount 地図に表示できる写真（撮影場所が登録され、位置情報を公開している写真）の枚数
   * @return 地図に表示できる写真が1枚以上ある場合、true
   */
  public Boolean isPublishableMappablePhotoCount(MappablePhotoCount mappablePhotoCount) {
    return mappablePhotoCount.value() > 0;
  }
}

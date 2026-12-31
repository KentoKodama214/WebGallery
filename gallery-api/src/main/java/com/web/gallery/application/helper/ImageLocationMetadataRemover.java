package com.web.gallery.application.helper;

import com.web.gallery.domain.model.photo.ImageFile;

/**
 * 画像ファイルの実バイナリから、撮影場所を特定できるメタデータ（EXIFのGPS情報・XMP等）を取り除くインターフェース
 *
 * <p>写真の位置情報の公開範囲はAPIのレスポンスで制御しているが、画像そのものに位置情報が残っていると、
 * 署名付きURLから画像を取得して解析するだけで撮影地点がわかってしまう。そのため保存前に取り除く
 */
public interface ImageLocationMetadataRemover {

  /**
   * 画像ファイルから撮影場所を特定できるメタデータを取り除く
   *
   * @param imageFile 画像ファイル
   * @return 位置情報を取り除いた画像ファイル（ファイル名・Content-Typeは元のまま）
   */
  ImageFile remove(ImageFile imageFile);
}

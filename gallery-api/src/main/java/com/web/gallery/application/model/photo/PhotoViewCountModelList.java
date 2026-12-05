package com.web.gallery.application.model.photo;

import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * PhotoViewCountModelのコレクションを表すクラス
 *
 * @param photoViewCountModelList {@link PhotoViewCountModel}のリスト
 */
public record PhotoViewCountModelList(List<PhotoViewCountModel> photoViewCountModelList)
    implements Iterable<PhotoViewCountModel> {

  public PhotoViewCountModelList {
    Objects.requireNonNull(photoViewCountModelList);
  }

  /**
   * PhotoViewCountModelのリストからPhotoViewCountModelListを生成する
   *
   * @param photoViewCountModelList {@link PhotoViewCountModel}のリスト
   * @return {@link PhotoViewCountModelList}
   */
  public static PhotoViewCountModelList of(List<PhotoViewCountModel> photoViewCountModelList) {
    return new PhotoViewCountModelList(photoViewCountModelList);
  }

  /**
   * 空のPhotoViewCountModelListを生成する
   *
   * @return {@link PhotoViewCountModelList}
   */
  public static PhotoViewCountModelList empty() {
    return PhotoViewCountModelList.of(List.of());
  }

  /**
   * 要素数を取得する
   *
   * @return 要素数
   */
  public Integer size() {
    return photoViewCountModelList.size();
  }

  /**
   * 要素が空かどうかを取得する
   *
   * @return 要素が空の場合はtrue
   */
  public Boolean isEmpty() {
    return photoViewCountModelList.isEmpty();
  }

  /**
   * 指定インデックスの要素を取得する
   *
   * @param index インデックス
   * @return {@link PhotoViewCountModel}
   */
  public PhotoViewCountModel get(int index) {
    return photoViewCountModelList.get(index);
  }

  /**
   * Streamに変換する
   *
   * @return {@link PhotoViewCountModel}のStream
   */
  public Stream<PhotoViewCountModel> stream() {
    return photoViewCountModelList.stream();
  }

  /**
   * Listに変換する
   *
   * @return {@link PhotoViewCountModel}のList
   */
  public List<PhotoViewCountModel> toList() {
    return photoViewCountModelList;
  }

  @Override
  public Iterator<PhotoViewCountModel> iterator() {
    return photoViewCountModelList.iterator();
  }
}

package com.web.gallery.application.model.photo;

import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * CountryViewCountModelのコレクションを表すクラス
 *
 * @param countryViewCountModelList {@link CountryViewCountModel}のリスト
 */
public record CountryViewCountModelList(List<CountryViewCountModel> countryViewCountModelList)
    implements Iterable<CountryViewCountModel> {

  public CountryViewCountModelList {
    Objects.requireNonNull(countryViewCountModelList);
  }

  /**
   * CountryViewCountModelのリストからCountryViewCountModelListを生成する
   *
   * @param countryViewCountModelList {@link CountryViewCountModel}のリスト
   * @return {@link CountryViewCountModelList}
   */
  public static CountryViewCountModelList of(
      List<CountryViewCountModel> countryViewCountModelList) {
    return new CountryViewCountModelList(countryViewCountModelList);
  }

  /**
   * 空のCountryViewCountModelListを生成する
   *
   * @return {@link CountryViewCountModelList}
   */
  public static CountryViewCountModelList empty() {
    return CountryViewCountModelList.of(List.of());
  }

  /**
   * 要素数を取得する
   *
   * @return 要素数
   */
  public Integer size() {
    return countryViewCountModelList.size();
  }

  /**
   * 要素が空かどうかを取得する
   *
   * @return 要素が空の場合はtrue
   */
  public Boolean isEmpty() {
    return countryViewCountModelList.isEmpty();
  }

  /**
   * 指定インデックスの要素を取得する
   *
   * @param index インデックス
   * @return {@link CountryViewCountModel}
   */
  public CountryViewCountModel get(int index) {
    return countryViewCountModelList.get(index);
  }

  /**
   * Streamに変換する
   *
   * @return {@link CountryViewCountModel}のStream
   */
  public Stream<CountryViewCountModel> stream() {
    return countryViewCountModelList.stream();
  }

  /**
   * Listに変換する
   *
   * @return {@link CountryViewCountModel}のList
   */
  public List<CountryViewCountModel> toList() {
    return countryViewCountModelList;
  }

  @Override
  public Iterator<CountryViewCountModel> iterator() {
    return countryViewCountModelList.iterator();
  }
}

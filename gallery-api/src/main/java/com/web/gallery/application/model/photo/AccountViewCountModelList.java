package com.web.gallery.application.model.photo;

import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * AccountViewCountModelのコレクションを表すクラス
 *
 * @param accountViewCountModelList {@link AccountViewCountModel}のリスト
 */
public record AccountViewCountModelList(List<AccountViewCountModel> accountViewCountModelList)
    implements Iterable<AccountViewCountModel> {

  public AccountViewCountModelList {
    Objects.requireNonNull(accountViewCountModelList);
  }

  /**
   * AccountViewCountModelのリストからAccountViewCountModelListを生成する
   *
   * @param accountViewCountModelList {@link AccountViewCountModel}のリスト
   * @return {@link AccountViewCountModelList}
   */
  public static AccountViewCountModelList of(
      List<AccountViewCountModel> accountViewCountModelList) {
    return new AccountViewCountModelList(accountViewCountModelList);
  }

  /**
   * 空のAccountViewCountModelListを生成する
   *
   * @return {@link AccountViewCountModelList}
   */
  public static AccountViewCountModelList empty() {
    return AccountViewCountModelList.of(List.of());
  }

  /**
   * 要素数を取得する
   *
   * @return 要素数
   */
  public Integer size() {
    return accountViewCountModelList.size();
  }

  /**
   * 要素が空かどうかを取得する
   *
   * @return 要素が空の場合はtrue
   */
  public Boolean isEmpty() {
    return accountViewCountModelList.isEmpty();
  }

  /**
   * 指定インデックスの要素を取得する
   *
   * @param index インデックス
   * @return {@link AccountViewCountModel}
   */
  public AccountViewCountModel get(int index) {
    return accountViewCountModelList.get(index);
  }

  /**
   * Streamに変換する
   *
   * @return {@link AccountViewCountModel}のStream
   */
  public Stream<AccountViewCountModel> stream() {
    return accountViewCountModelList.stream();
  }

  /**
   * Listに変換する
   *
   * @return {@link AccountViewCountModel}のList
   */
  public List<AccountViewCountModel> toList() {
    return accountViewCountModelList;
  }

  @Override
  public Iterator<AccountViewCountModel> iterator() {
    return accountViewCountModelList.iterator();
  }
}

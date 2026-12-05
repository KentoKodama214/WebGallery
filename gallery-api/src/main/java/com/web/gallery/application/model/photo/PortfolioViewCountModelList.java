package com.web.gallery.application.model.photo;

import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * PortfolioViewCountModelのコレクションを表すクラス
 *
 * @param portfolioViewCountModelList {@link PortfolioViewCountModel}のリスト
 */
public record PortfolioViewCountModelList(List<PortfolioViewCountModel> portfolioViewCountModelList)
    implements Iterable<PortfolioViewCountModel> {

  public PortfolioViewCountModelList {
    Objects.requireNonNull(portfolioViewCountModelList);
  }

  /**
   * PortfolioViewCountModelのリストからPortfolioViewCountModelListを生成する
   *
   * @param portfolioViewCountModelList {@link PortfolioViewCountModel}のリスト
   * @return {@link PortfolioViewCountModelList}
   */
  public static PortfolioViewCountModelList of(
      List<PortfolioViewCountModel> portfolioViewCountModelList) {
    return new PortfolioViewCountModelList(portfolioViewCountModelList);
  }

  /**
   * 空のPortfolioViewCountModelListを生成する
   *
   * @return {@link PortfolioViewCountModelList}
   */
  public static PortfolioViewCountModelList empty() {
    return PortfolioViewCountModelList.of(List.of());
  }

  /**
   * 要素数を取得する
   *
   * @return 要素数
   */
  public Integer size() {
    return portfolioViewCountModelList.size();
  }

  /**
   * 要素が空かどうかを取得する
   *
   * @return 要素が空の場合はtrue
   */
  public Boolean isEmpty() {
    return portfolioViewCountModelList.isEmpty();
  }

  /**
   * 指定インデックスの要素を取得する
   *
   * @param index インデックス
   * @return {@link PortfolioViewCountModel}
   */
  public PortfolioViewCountModel get(int index) {
    return portfolioViewCountModelList.get(index);
  }

  /**
   * Streamに変換する
   *
   * @return {@link PortfolioViewCountModel}のStream
   */
  public Stream<PortfolioViewCountModel> stream() {
    return portfolioViewCountModelList.stream();
  }

  /**
   * Listに変換する
   *
   * @return {@link PortfolioViewCountModel}のList
   */
  public List<PortfolioViewCountModel> toList() {
    return portfolioViewCountModelList;
  }

  @Override
  public Iterator<PortfolioViewCountModel> iterator() {
    return portfolioViewCountModelList.iterator();
  }
}

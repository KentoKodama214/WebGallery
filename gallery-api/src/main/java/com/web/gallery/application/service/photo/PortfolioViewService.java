package com.web.gallery.application.service.photo;

import com.web.gallery.application.model.photo.PortfolioViewModel;

/** 公開ページでのポートフォリオの閲覧に関するビジネスロジックを扱うServiceクラス */
public interface PortfolioViewService {
  /**
   * 公開ページでのポートフォリオの閲覧を記録する
   *
   * <p>以下のいずれかに該当する場合は記録しない（呼び出し元へはエラーとして返さない）
   *
   * <ul>
   *   <li>ポートフォリオ所有者のアカウントが存在しない場合
   *   <li>ポートフォリオが存在しない、または公開中でない場合
   *   <li>閲覧者がポートフォリオの所有者本人の場合
   * </ul>
   *
   * @param portfolioViewModel {@link PortfolioViewModel}
   */
  void recordView(PortfolioViewModel portfolioViewModel);
}

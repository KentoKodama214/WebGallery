package com.web.gallery.infrastructure.persistence.mapper.photo;

import com.web.gallery.infrastructure.persistence.entity.photo.PortfolioViewLog;
import com.web.gallery.infrastructure.persistence.entity.photo.PortfolioViewLogCondition;
import org.apache.ibatis.annotations.Mapper;

/**
 * ポートフォリオ閲覧ログテーブルのMapperクラス
 *
 * @author Kento Kodama
 * @version 1.0.0
 * @since 1.0.0
 */
@Mapper
public interface PortfolioViewLogMapper {
  /**
   * 対象のポートフォリオが公開中の場合に限り、ポートフォリオ閲覧ログを登録する
   *
   * <p>公開状態の確認と登録を単一のSQLで行う（確認と登録の間に下書きへ戻された・削除された場合に記録しないため）。 下書き・存在しないポートフォリオの場合は何も登録しない
   *
   * @param portfolioViewLog {@link PortfolioViewLog}
   * @return 登録件数（公開中でない場合は0）
   */
  public Integer insertIfPublished(PortfolioViewLog portfolioViewLog);

  /**
   * 指定アカウントが「閲覧者」として残したログを匿名化する
   *
   * <p>閲覧者のアカウント番号を未ログイン相当のセンチネル値（0）へ、IPアドレス・国・地域を空文字へ更新する。
   * 退会時に、所有者側の閲覧数の分析データを残したまま退会者の個人データだけを消すために用いる
   *
   * @param accountNo 閲覧者のアカウント番号
   * @return 更新件数
   */
  public Integer anonymizeViewer(Long accountNo);

  /**
   * 抽出条件に該当するポートフォリオ閲覧ログを削除する
   *
   * <p>ポートフォリオ・アカウントの物理削除に先立って、外部キー制約に抵触しないよう削除する
   *
   * @param condition {@link PortfolioViewLogCondition}
   * @return 削除件数
   */
  public Integer delete(PortfolioViewLogCondition condition);
}

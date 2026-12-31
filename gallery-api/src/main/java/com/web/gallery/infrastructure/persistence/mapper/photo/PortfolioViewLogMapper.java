package com.web.gallery.infrastructure.persistence.mapper.photo;

import com.web.gallery.infrastructure.persistence.dto.photo.AccountViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.CountryViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.PortfolioViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.ViewStatisticsGetDto;
import com.web.gallery.infrastructure.persistence.entity.photo.PortfolioViewLog;
import com.web.gallery.infrastructure.persistence.entity.photo.PortfolioViewLogCondition;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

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
   * @param dedupWindowMinutes 重複排除の時間幅（分）
   * @return 登録件数（公開中でない場合、または重複排除の時間幅内に同じ記録がある場合は0）
   */
  public Integer insertIfPublished(
      @Param("log") PortfolioViewLog portfolioViewLog,
      @Param("dedupWindowMinutes") Integer dedupWindowMinutes);

  /**
   * 重複排除の判定を直列化するためのトランザクションレベルのアドバイザリロックを取得する
   *
   * <p>トランザクション終了時に自動で解放される
   *
   * @param lockKey ロックキー（対象・送信元IP・閲覧者を連結した文字列）
   * @return 常に1（ロック取得の完了を表す）
   */
  public Integer lockForDedup(@Param("lockKey") String lockKey);

  /**
   * 保持期間を過ぎたログを削除する
   *
   * @param retentionDays 保持日数
   * @return 削除件数
   */
  public Integer deleteExpired(@Param("retentionDays") Integer retentionDays);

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

  /**
   * 期間内のポートフォリオごとの閲覧数を、閲覧数の多い順に上位から取得する
   *
   * <p>同数の場合はアカウント番号・ポートフォリオ番号の昇順とする
   *
   * @param dto {@link ViewStatisticsGetDto}
   * @return {@link PortfolioViewCountDto}のリスト
   */
  public List<PortfolioViewCountDto> selectPortfolioRanking(ViewStatisticsGetDto dto);

  /**
   * 期間内のポートフォリオ所有者のアカウントごとの閲覧数を、閲覧数の多い順に上位から取得する
   *
   * <p>同数の場合はアカウント番号の昇順とする
   *
   * @param dto {@link ViewStatisticsGetDto}
   * @return {@link AccountViewCountDto}のリスト
   */
  public List<AccountViewCountDto> selectAccountRanking(ViewStatisticsGetDto dto);

  /**
   * 期間内のアカウントごとのポートフォリオ別の閲覧数の内訳を取得する
   *
   * <p>{@link #selectAccountRanking}と同じ上位のアカウントについて、アカウントの閲覧数の多い順に、 アカウント内では閲覧数の多いポートフォリオから上位のみを並べる
   *
   * @param dto {@link ViewStatisticsGetDto}
   * @return {@link PortfolioViewCountDto}のリスト
   */
  public List<PortfolioViewCountDto> selectAccountPortfolioBreakdown(ViewStatisticsGetDto dto);

  /**
   * 期間内の閲覧者の国ごとの閲覧数を、閲覧数の多い順に全件取得する
   *
   * <p>国を解決できなかった閲覧（空文字）も1件の国として集計する。同数の場合は国コードの昇順とする
   *
   * @param dto {@link ViewStatisticsGetDto}
   * @return {@link CountryViewCountDto}のリスト
   */
  public List<CountryViewCountDto> selectCountryRanking(ViewStatisticsGetDto dto);
}

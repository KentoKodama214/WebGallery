package com.web.gallery.infrastructure.persistence.mapper.photo;

import com.web.gallery.infrastructure.persistence.entity.photo.PhotoListFilterLog;
import com.web.gallery.infrastructure.persistence.entity.photo.PhotoListFilterLogCondition;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 写真一覧絞り込みログテーブルのMapperクラス
 *
 * @author Kento Kodama
 * @version 1.0.0
 * @since 1.0.0
 */
@Mapper
public interface PhotoListFilterLogMapper {
  /**
   * 写真一覧絞り込みログを登録する
   *
   * @param photoListFilterLog {@link PhotoListFilterLog}
   * @param dedupWindowMinutes 重複排除の時間幅（分）
   * @param maxRecordsPerWindow 同じギャラリー・送信元ネットワーク・閲覧者が時間幅内に残せる記録の上限件数
   * @return 登録件数（重複排除の時間幅内に同じ記録がある場合、または上限件数に達している場合は0）
   */
  public Integer insert(
      @Param("log") PhotoListFilterLog photoListFilterLog,
      @Param("dedupWindowMinutes") Integer dedupWindowMinutes,
      @Param("maxRecordsPerWindow") Integer maxRecordsPerWindow);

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
   * <p>閲覧者のアカウント番号を未ログイン相当のセンチネル値（0）へ、検索キーワード・リファラ・ IPアドレス・国・地域を空文字へ更新する。退会時に、所有者側の分析データを残したまま
   * 退会者の個人データだけを消すために用いる
   *
   * @param accountNo 閲覧者のアカウント番号
   * @return 更新件数
   */
  public Integer anonymizeViewer(Long accountNo);

  /**
   * 抽出条件に該当する写真一覧絞り込みログを削除する
   *
   * <p>アカウント削除時に、外部キー制約に抵触しないよう先に削除する
   *
   * @param condition {@link PhotoListFilterLogCondition}
   * @return 削除件数
   */
  public Integer delete(PhotoListFilterLogCondition condition);
}

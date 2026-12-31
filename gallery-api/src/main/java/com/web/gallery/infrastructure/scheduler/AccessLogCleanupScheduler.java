package com.web.gallery.infrastructure.scheduler;

import com.web.gallery.application.service.photo.ViewStatisticsService;
import com.web.gallery.domain.constant.Consts;
import com.web.gallery.infrastructure.scheduler.lock.SchedulerLock;
import com.web.gallery.infrastructure.scheduler.lock.SchedulerLockNameEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 保持期間を過ぎた閲覧ログ（写真詳細・ポートフォリオ）・写真一覧の絞り込みログを定期的に削除するスケジューラークラス
 *
 * <p>閲覧ログは未ログインでも書き込まれ、IPアドレス・国・地域などの個人に関わる情報を含むため、 保持期間（{@code
 * app.access-log.retention-days}）を過ぎた行を日次で削除する。
 *
 * <p>複数インスタンス構成では {@link SchedulerLock} によるアドバイザリーロックで多重実行を防止する。 個別インスタンスでスケジュール自体を無効化したい場合は {@code
 * app.scheduler.access-log-cleanup-enabled=false} を指定する（未設定時は有効）。
 *
 * @author Kento Kodama
 * @version 1.0.0
 * @since 1.0.0
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
    prefix = "app.scheduler",
    name = "access-log-cleanup-enabled",
    matchIfMissing = true)
public class AccessLogCleanupScheduler {

  private final SchedulerLock schedulerLock;
  private final ViewStatisticsService viewStatisticsService;

  /** 保持期間を過ぎた閲覧ログ・写真一覧の絞り込みログを削除する（毎日4:30 JSTに実行） */
  @Scheduled(cron = "0 30 4 * * *", zone = Consts.ZONE_ID_ASIA_TOKYO)
  public void purgeExpiredAccessLogs() {
    schedulerLock.runIfLocked(
        SchedulerLockNameEnum.ACCESS_LOG_CLEANUP, viewStatisticsService::purgeExpiredAccessLogs);
  }
}

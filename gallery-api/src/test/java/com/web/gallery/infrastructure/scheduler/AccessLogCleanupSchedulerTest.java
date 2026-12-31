package com.web.gallery.infrastructure.scheduler;

import static org.mockito.Mockito.*;

import com.web.gallery.application.service.photo.ViewStatisticsService;
import com.web.gallery.infrastructure.scheduler.lock.SchedulerLock;
import com.web.gallery.infrastructure.scheduler.lock.SchedulerLockNameEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@ExtendWith(MockitoExtension.class)
public class AccessLogCleanupSchedulerTest {
  @InjectMocks private AccessLogCleanupScheduler accessLogCleanupScheduler;

  @Mock private SchedulerLock schedulerLock;

  @Mock private ViewStatisticsService viewStatisticsService;

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class purgeExpiredAccessLogs {
    @Test
    @Order(1)
    @DisplayName("正常系：ACCESS_LOG_CLEANUPロックを介して閲覧ログ削除処理を実行する")
    void purgeExpiredAccessLogs_runsUnderLock() {
      doAnswer(
              invocation -> {
                invocation.getArgument(1, Runnable.class).run();
                return null;
              })
          .when(schedulerLock)
          .runIfLocked(eq(SchedulerLockNameEnum.ACCESS_LOG_CLEANUP), any(Runnable.class));

      accessLogCleanupScheduler.purgeExpiredAccessLogs();

      verify(schedulerLock, times(1))
          .runIfLocked(eq(SchedulerLockNameEnum.ACCESS_LOG_CLEANUP), any(Runnable.class));
      verify(viewStatisticsService, times(1)).purgeExpiredAccessLogs();
    }

    @Test
    @Order(2)
    @DisplayName("正常系：ロックを取得できなかった場合は閲覧ログ削除処理を実行しない")
    void purgeExpiredAccessLogs_skippedWhenLockNotAcquired() {
      // runIfLocked が task を実行しない（ロック未取得）ケースを模倣し、何もしない
      accessLogCleanupScheduler.purgeExpiredAccessLogs();

      verify(viewStatisticsService, never()).purgeExpiredAccessLogs();
    }
  }
}

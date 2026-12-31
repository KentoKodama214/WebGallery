package com.web.gallery.infrastructure.config;

import com.web.gallery.application.config.AccessLogConfig;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.ymlの閲覧ログ・写真一覧の絞り込みログに関するプロパティを保持するConfigクラス
 *
 * @author Kento Kodama
 * @version 1.0.0
 * @since 1.0.0
 */
@RequiredArgsConstructor
@Getter
@ConfigurationProperties(prefix = "app.access-log")
public class AccessLogConfigImpl implements AccessLogConfig {
  /** 重複排除の時間幅（分） */
  private final Integer dedupWindowMinutes;

  /** 写真一覧の絞り込みログで、同じギャラリー・送信元ネットワーク・閲覧者が重複排除の時間幅内に残せる記録の上限件数 */
  private final Integer filterLogMaxPerWindow;

  /** ログの保持日数 */
  private final Integer retentionDays;
}

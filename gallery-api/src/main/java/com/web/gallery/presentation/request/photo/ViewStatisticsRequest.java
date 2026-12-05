package com.web.gallery.presentation.request.photo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

/** 管理者用アクセス解析の集計期間を保持するリクエストパラメータクラス */
@Schema(description = "管理者用アクセス解析リクエスト")
@Data
public class ViewStatisticsRequest {
  /** 集計期間の開始日（日本時間。この日を含む） */
  @Schema(description = "集計期間の開始日（日本時間。この日を含む）", example = "2026-11-01")
  @NotNull(message = "{validation.common.notBlank}")
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate fromDate;

  /** 集計期間の終了日（日本時間。この日を含む） */
  @Schema(description = "集計期間の終了日（日本時間。この日を含む）", example = "2026-11-30")
  @NotNull(message = "{validation.common.notBlank}")
  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
  private LocalDate toDate;

  /**
   * 開始日が終了日以前かどうかを検証する
   *
   * <p>いずれかが未指定の場合は{@code @NotNull}で検出するため、ここでは妥当とみなす
   *
   * @return 開始日が終了日以前の場合はtrue
   */
  @Schema(hidden = true)
  @AssertTrue(message = "{validation.viewStatistics.period}")
  public boolean isPeriodValid() {
    if (fromDate == null || toDate == null) {
      return true;
    }
    return !fromDate.isAfter(toDate);
  }
}

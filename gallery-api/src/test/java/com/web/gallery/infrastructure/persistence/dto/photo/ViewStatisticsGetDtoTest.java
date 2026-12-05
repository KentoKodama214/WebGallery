package com.web.gallery.infrastructure.persistence.dto.photo;

import static org.junit.jupiter.api.Assertions.*;

import com.web.gallery.application.model.photo.ViewStatisticsGetModel;
import com.web.gallery.domain.constant.Consts;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
class ViewStatisticsGetDtoTest {

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class from {
    @Test
    @Order(1)
    @DisplayName("正常系：集計期間がそのまま転写され、取得件数の上限に定数が設定されること")
    void from_success() {
      OffsetDateTime fromDateTime = OffsetDateTime.of(2026, 11, 1, 0, 0, 0, 0, Consts.JST);
      OffsetDateTime toDateTime = OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, Consts.JST);

      ViewStatisticsGetDto actual =
          ViewStatisticsGetDto.from(
              ViewStatisticsGetModel.builder()
                  .fromDateTime(fromDateTime)
                  .toDateTime(toDateTime)
                  .build());

      assertEquals(fromDateTime, actual.getFromDateTime());
      assertEquals(toDateTime, actual.getToDateTime());
      assertEquals(100, actual.getRankingLimit());
      assertEquals(5, actual.getBreakdownItemLimit());
    }
  }
}

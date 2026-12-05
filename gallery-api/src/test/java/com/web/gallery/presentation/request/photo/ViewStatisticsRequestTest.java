package com.web.gallery.presentation.request.photo;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
class ViewStatisticsRequestTest {

  private ViewStatisticsRequest request(LocalDate fromDate, LocalDate toDate) {
    ViewStatisticsRequest request = new ViewStatisticsRequest();
    request.setFromDate(fromDate);
    request.setToDate(toDate);
    return request;
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class isPeriodValid {
    @Test
    @Order(1)
    @DisplayName("正常系：開始日が終了日より前の場合、trueを返すこと")
    void isPeriodValid_before() {
      assertTrue(request(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)).isPeriodValid());
    }

    @Test
    @Order(2)
    @DisplayName("正常系：開始日と終了日が同じ日の場合、trueを返すこと")
    void isPeriodValid_same_day() {
      assertTrue(request(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 1)).isPeriodValid());
    }

    @Test
    @Order(3)
    @DisplayName("異常系：開始日が終了日より後の場合、falseを返すこと")
    void isPeriodValid_after() {
      assertFalse(request(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 1)).isPeriodValid());
    }

    @Test
    @Order(4)
    @DisplayName("正常系：開始日が未指定の場合、@NotNullで検出するためtrueを返すこと")
    void isPeriodValid_fromDate_null() {
      assertTrue(request(null, LocalDate.of(2026, 11, 1)).isPeriodValid());
    }

    @Test
    @Order(5)
    @DisplayName("正常系：終了日が未指定の場合、@NotNullで検出するためtrueを返すこと")
    void isPeriodValid_toDate_null() {
      assertTrue(request(LocalDate.of(2026, 11, 1), null).isPeriodValid());
    }
  }
}

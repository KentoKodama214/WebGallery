package com.web.gallery.domain.model.common;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
class RefererTest {

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class constructor {
    @Test
    @Order(1)
    @DisplayName("正常系：nullでない値を指定した場合、インスタンスが生成されること")
    void constructor_success() {
      Referer actual = new Referer("https://example.com/");

      assertEquals("https://example.com/", actual.value());
    }

    @Test
    @Order(2)
    @DisplayName("異常系：nullを指定した場合、IllegalArgumentExceptionをスローすること")
    void constructor_null() {
      assertThrows(IllegalArgumentException.class, () -> new Referer(null));
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class toOrigin {
    @Test
    @Order(1)
    @DisplayName("正常系：パス・クエリ文字列・フラグメントを除き、スキームとホストを小文字にしたオリジンを返すこと")
    void toOrigin_success() {
      assertEquals(
          new Referer("https://example.com"),
          new Referer("HTTPS://Example.COM/search?q=keyword&token=abc#top").toOrigin());
    }

    @Test
    @Order(2)
    @DisplayName("正常系：既定以外のポート番号は残すこと")
    void toOrigin_withPort() {
      assertEquals(
          new Referer("http://localhost:3000"),
          new Referer("http://localhost:3000/aaaaaaaa/photo_list").toOrigin());
    }

    @Test
    @Order(3)
    @DisplayName("異常系：空文字・http(s)以外のスキーム・解釈できない値の場合、空文字を返すこと")
    void toOrigin_invalid() {
      assertEquals(new Referer(""), new Referer("").toOrigin());
      assertEquals(new Referer(""), new Referer("javascript:alert(1)").toOrigin());
      assertEquals(new Referer(""), new Referer("android-app://com.example/").toOrigin());
      assertEquals(new Referer(""), new Referer("https://exa mple.com/").toOrigin());
      assertEquals(new Referer(""), new Referer("/relative/path").toOrigin());
    }
  }
}

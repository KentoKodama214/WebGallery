package com.web.gallery.domain.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.web.gallery.domain.model.photo.PhotoCount;
import com.web.gallery.domain.model.photo.TemplateSettings;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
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
class AlbumTemplateSettingsPolicyTest {

  @InjectMocks private AlbumTemplateSettingsPolicy policy;

  @Mock private FrameTemplateSettingsPolicy frameTemplateSettingsPolicy;

  private static final Map<String, Object> PAGE_SIZE = Map.of("width", 210, "height", 297);

  /** 写真枠2件の妥当なページ */
  private static final Map<String, Object> PAGE_TWO_SLOTS =
      Map.of("frame", Map.of("size", Map.of("width", 210, "height", 297)), "frameTemplateNo", 1);

  /** 写真枠3件の妥当なページ */
  private static final Map<String, Object> PAGE_THREE_SLOTS =
      Map.of("frame", Map.of("size", Map.of("width", 297, "height", 210)), "frameTemplateNo", 2);

  /** 額縁型の設定として不正なページ */
  private static final Map<String, Object> PAGE_INVALID = Map.of("frame", List.of());

  /** ページのサイズとページの一覧に、指定した項目を上書き・追加したポートフォリオ単位の設定 */
  private static TemplateSettings settings(Map<String, Object> overrides) {
    Map<String, Object> value = new HashMap<>();
    value.put("pageSize", PAGE_SIZE);
    value.put("pages", List.of(PAGE_TWO_SLOTS, PAGE_THREE_SLOTS));
    value.putAll(overrides);
    return new TemplateSettings(value);
  }

  @BeforeEach
  void setUp() {
    // ページごとの妥当性・写真枠の数は額縁型のPolicyに委譲する
    TemplateSettings twoSlots = new TemplateSettings(PAGE_TWO_SLOTS);
    TemplateSettings threeSlots = new TemplateSettings(PAGE_THREE_SLOTS);
    lenient().doReturn(true).when(frameTemplateSettingsPolicy).isValidTemplateSettings(twoSlots);
    lenient().doReturn(true).when(frameTemplateSettingsPolicy).isValidTemplateSettings(threeSlots);
    lenient()
        .doReturn(false)
        .when(frameTemplateSettingsPolicy)
        .isValidTemplateSettings(new TemplateSettings(PAGE_INVALID));
    lenient().doReturn(2).when(frameTemplateSettingsPolicy).countSlots(twoSlots);
    lenient().doReturn(3).when(frameTemplateSettingsPolicy).countSlots(threeSlots);
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class isValidTemplateSettings {
    @Test
    @Order(1)
    @DisplayName("正常系：ページのサイズと妥当なページの一覧を設定した場合、妥当と判定すること")
    void isValidTemplateSettings_valid() {
      assertTrue(policy.isValidTemplateSettings(settings(Map.of())));
    }

    @Test
    @Order(2)
    @DisplayName("正常系：ページの一覧が未設定・空の場合（下書き）、妥当と判定すること")
    void isValidTemplateSettings_noPages() {
      assertTrue(
          policy.isValidTemplateSettings(new TemplateSettings(Map.of("pageSize", PAGE_SIZE))));
      assertTrue(policy.isValidTemplateSettings(settings(Map.of("pages", List.of()))));
    }

    @Test
    @Order(3)
    @DisplayName("異常系：未知の項目を含む場合、不正と判定すること")
    void isValidTemplateSettings_unknownKey() {
      assertFalse(policy.isValidTemplateSettings(settings(Map.of("frame", Map.of()))));
    }

    @Test
    @Order(4)
    @DisplayName("異常系：ページのサイズが未設定・項目の過不足・数値でない場合、不正と判定すること")
    void isValidTemplateSettings_invalidPageSize() {
      assertFalse(policy.isValidTemplateSettings(new TemplateSettings(Map.of("pages", List.of()))));
      assertFalse(
          policy.isValidTemplateSettings(settings(Map.of("pageSize", Map.of("width", 210)))));
      assertFalse(
          policy.isValidTemplateSettings(
              settings(Map.of("pageSize", Map.of("width", 210, "height", 297, "depth", 1)))));
      assertFalse(
          policy.isValidTemplateSettings(
              settings(Map.of("pageSize", Map.of("width", "210", "height", 297)))));
    }

    @Test
    @Order(5)
    @DisplayName("正常系：ページのサイズが下限（50mm）・上限（3000mm）ちょうどの場合、妥当と判定すること")
    void isValidTemplateSettings_pageSizeAtLimit() {
      assertTrue(
          policy.isValidTemplateSettings(
              settings(Map.of("pageSize", Map.of("width", 50, "height", 3000)))));
    }

    @Test
    @Order(6)
    @DisplayName("異常系：ページのサイズが下限未満・上限超過の場合、不正と判定すること")
    void isValidTemplateSettings_pageSizeOutOfRange() {
      assertFalse(
          policy.isValidTemplateSettings(
              settings(Map.of("pageSize", Map.of("width", 49.9, "height", 297)))));
      assertFalse(
          policy.isValidTemplateSettings(
              settings(Map.of("pageSize", Map.of("width", 210, "height", 3000.1)))));
    }

    @Test
    @Order(7)
    @DisplayName("正常系：ページ数が上限（100ページ）ちょうどの場合、妥当と判定すること")
    void isValidTemplateSettings_pagesAtLimit() {
      assertTrue(
          policy.isValidTemplateSettings(
              settings(Map.of("pages", Collections.nCopies(100, PAGE_TWO_SLOTS)))));
    }

    @Test
    @Order(8)
    @DisplayName("異常系：ページ数が上限超過（101ページ）の場合、ページを判定せずに不正と判定すること")
    void isValidTemplateSettings_tooManyPages() {
      assertFalse(
          policy.isValidTemplateSettings(
              settings(Map.of("pages", Collections.nCopies(101, PAGE_TWO_SLOTS)))));
      verify(frameTemplateSettingsPolicy, never()).isValidTemplateSettings(any());
    }

    @Test
    @Order(9)
    @DisplayName("異常系：ページの一覧が配列でない・オブジェクトでないページを含む場合、不正と判定すること")
    void isValidTemplateSettings_invalidPagesType() {
      assertFalse(policy.isValidTemplateSettings(settings(Map.of("pages", PAGE_TWO_SLOTS))));
      assertFalse(
          policy.isValidTemplateSettings(settings(Map.of("pages", List.of(PAGE_TWO_SLOTS, 1)))));
    }

    @Test
    @Order(10)
    @DisplayName("異常系：額縁型の設定として不正なページを含む場合、不正と判定すること")
    void isValidTemplateSettings_invalidPage() {
      assertFalse(
          policy.isValidTemplateSettings(
              settings(Map.of("pages", List.of(PAGE_TWO_SLOTS, PAGE_INVALID)))));
    }

    @Test
    @Order(11)
    @DisplayName("正常系：表紙に額縁型の設定として妥当な額縁を設定した場合、妥当と判定すること")
    void isValidTemplateSettings_validCover() {
      assertTrue(policy.isValidTemplateSettings(settings(Map.of("cover", PAGE_THREE_SLOTS))));
    }

    @Test
    @Order(12)
    @DisplayName("異常系：表紙がオブジェクトでない・額縁型の設定として不正な場合、不正と判定すること")
    void isValidTemplateSettings_invalidCover() {
      assertFalse(policy.isValidTemplateSettings(settings(Map.of("cover", List.of()))));
      assertFalse(policy.isValidTemplateSettings(settings(Map.of("cover", PAGE_INVALID))));
    }

    @Test
    @Order(13)
    @DisplayName("正常系：裏表紙に額縁型の設定として妥当な額縁を設定した場合、妥当と判定すること")
    void isValidTemplateSettings_validBackCover() {
      assertTrue(policy.isValidTemplateSettings(settings(Map.of("backCover", PAGE_THREE_SLOTS))));
    }

    @Test
    @Order(14)
    @DisplayName("異常系：裏表紙がオブジェクトでない・額縁型の設定として不正な場合、不正と判定すること")
    void isValidTemplateSettings_invalidBackCover() {
      assertFalse(policy.isValidTemplateSettings(settings(Map.of("backCover", "裏表紙"))));
      assertFalse(policy.isValidTemplateSettings(settings(Map.of("backCover", PAGE_INVALID))));
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class isValidPhotoSettings {
    @Test
    @Order(1)
    @DisplayName("正常系：写真単位の設定が空の場合、妥当と判定すること")
    void isValidPhotoSettings_empty() {
      assertTrue(policy.isValidPhotoSettings(TemplateSettings.empty()));
    }

    @Test
    @Order(2)
    @DisplayName("異常系：写真単位の設定に項目がある場合、不正と判定すること")
    void isValidPhotoSettings_notEmpty() {
      assertFalse(policy.isValidPhotoSettings(new TemplateSettings(Map.of("theme", "テーマ"))));
    }
  }

  @Nested
  @Order(3)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class isPublishable {
    @Test
    @Order(1)
    @DisplayName("正常系：全ページの写真枠の数の合計と写真の枚数が一致する場合、公開できると判定すること")
    void isPublishable_slotCountMatches() {
      assertTrue(policy.isPublishable(settings(Map.of()), new PhotoCount(5)));
    }

    @Test
    @Order(2)
    @DisplayName("異常系：写真の枚数が写真枠の数の合計より少ない・多い場合、公開できないと判定すること")
    void isPublishable_slotCountMismatch() {
      assertFalse(policy.isPublishable(settings(Map.of()), new PhotoCount(4)));
      assertFalse(policy.isPublishable(settings(Map.of()), new PhotoCount(6)));
    }

    @Test
    @Order(3)
    @DisplayName("異常系：写真が0枚の場合、公開できないと判定すること")
    void isPublishable_noPhoto() {
      assertFalse(policy.isPublishable(settings(Map.of()), new PhotoCount(0)));
    }

    @Test
    @Order(4)
    @DisplayName("異常系：ページが0件の場合、公開できないと判定すること")
    void isPublishable_noPages() {
      assertFalse(policy.isPublishable(settings(Map.of("pages", List.of())), new PhotoCount(5)));
      assertFalse(
          policy.isPublishable(
              new TemplateSettings(Map.of("pageSize", PAGE_SIZE)), new PhotoCount(5)));
    }

    @Test
    @Order(5)
    @DisplayName("異常系：設定が不正な場合、公開できないと判定すること")
    void isPublishable_invalidSettings() {
      assertFalse(policy.isPublishable(TemplateSettings.empty(), new PhotoCount(5)));
    }

    @Test
    @Order(6)
    @DisplayName("正常系・異常系：表紙がある場合、表紙と全ページの写真枠の数の合計と写真の枚数が一致する場合だけ公開できると判定すること")
    void isPublishable_withCover() {
      // 表紙（写真枠3）＋ページ（2＋3）＝8枚
      TemplateSettings withCover = settings(Map.of("cover", PAGE_THREE_SLOTS));
      assertTrue(policy.isPublishable(withCover, new PhotoCount(8)));
      assertFalse(policy.isPublishable(withCover, new PhotoCount(5)));
    }

    @Test
    @Order(7)
    @DisplayName("正常系・異常系：表紙・裏表紙がある場合、表紙・全ページ・裏表紙の写真枠の数の合計と写真の枚数が一致する場合だけ公開できると判定すること")
    void isPublishable_withBackCover() {
      // 表紙（写真枠3）＋ページ（2＋3）＋裏表紙（写真枠2）＝10枚
      TemplateSettings withCovers =
          settings(Map.of("cover", PAGE_THREE_SLOTS, "backCover", PAGE_TWO_SLOTS));
      assertTrue(policy.isPublishable(withCovers, new PhotoCount(10)));
      assertFalse(policy.isPublishable(withCovers, new PhotoCount(8)));
    }
  }

  @Nested
  @Order(4)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class isPublishablePhotoSettings {
    @Test
    @Order(1)
    @DisplayName("正常系：写真単位の設定によらず、公開できると判定すること")
    void isPublishablePhotoSettings_always() {
      assertTrue(policy.isPublishablePhotoSettings(TemplateSettings.empty()));
    }
  }
}

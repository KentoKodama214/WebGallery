package com.web.gallery.domain.service;

import static org.junit.jupiter.api.Assertions.*;

import com.web.gallery.domain.model.photo.MappablePhotoCount;
import com.web.gallery.domain.model.photo.PhotoCount;
import com.web.gallery.domain.model.photo.TemplateSettings;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@ExtendWith(MockitoExtension.class)
class MapTemplateSettingsPolicyTest {
  private final MapTemplateSettingsPolicy policy = new MapTemplateSettingsPolicy();

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class isValidTemplateSettings {
    @Test
    @Order(1)
    @DisplayName("正常系：設定が空の場合、trueを返すこと")
    void isValidTemplateSettings_empty() {
      assertTrue(policy.isValidTemplateSettings(TemplateSettings.empty()));
    }

    @Test
    @Order(2)
    @DisplayName("異常系：項目を含む場合、falseを返すこと")
    void isValidTemplateSettings_unknownKey() {
      assertFalse(policy.isValidTemplateSettings(new TemplateSettings(Map.of("zoom", 5))));
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class isValidPhotoSettings {
    @Test
    @Order(1)
    @DisplayName("正常系：設定が空の場合、trueを返すこと")
    void isValidPhotoSettings_empty() {
      assertTrue(policy.isValidPhotoSettings(TemplateSettings.empty()));
    }

    @Test
    @Order(2)
    @DisplayName("異常系：項目を含む場合、falseを返すこと")
    void isValidPhotoSettings_unknownKey() {
      assertFalse(policy.isValidPhotoSettings(new TemplateSettings(Map.of("theme", "京都"))));
    }
  }

  @Nested
  @Order(3)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class isPublishable {
    @Test
    @Order(1)
    @DisplayName("正常系：写真が1枚の場合、trueを返すこと")
    void isPublishable_onePhoto() {
      assertTrue(policy.isPublishable(TemplateSettings.empty(), new PhotoCount(1)));
    }

    @Test
    @Order(2)
    @DisplayName("異常系：写真が0枚の場合、falseを返すこと")
    void isPublishable_noPhoto() {
      assertFalse(policy.isPublishable(TemplateSettings.empty(), new PhotoCount(0)));
    }
  }

  @Nested
  @Order(4)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class isPublishablePhotoSettings {
    @Test
    @Order(1)
    @DisplayName("正常系：写真単位の設定を持たないため、常にtrueを返すこと")
    void isPublishablePhotoSettings_always() {
      assertTrue(policy.isPublishablePhotoSettings(TemplateSettings.empty()));
    }
  }

  @Nested
  @Order(5)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class isPublishableMappablePhotoCount {
    @Test
    @Order(1)
    @DisplayName("正常系：地図に表示できる写真が1枚の場合、trueを返すこと")
    void isPublishableMappablePhotoCount_one() {
      assertTrue(policy.isPublishableMappablePhotoCount(new MappablePhotoCount(1)));
    }

    @Test
    @Order(2)
    @DisplayName("異常系：地図に表示できる写真が0枚の場合、falseを返すこと")
    void isPublishableMappablePhotoCount_zero() {
      assertFalse(policy.isPublishableMappablePhotoCount(new MappablePhotoCount(0)));
    }
  }
}

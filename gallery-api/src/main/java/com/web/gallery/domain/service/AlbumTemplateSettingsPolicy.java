package com.web.gallery.domain.service;

import com.web.gallery.domain.constant.Consts;
import com.web.gallery.domain.model.photo.PhotoCount;
import com.web.gallery.domain.model.photo.TemplateSettings;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * アルバム型テンプレートの設定に関するビジネスルールを判定するドメインサービス
 *
 * <p>アルバム型は、額縁テンプレートを1ページずつ当てはめたページを見開きで並べ、ページを捲って見せる。 ポートフォリオ単位の設定として{@code
 * pageSize}（全ページ共通のページのサイズ。{@code width}・{@code height}（mm））・ {@code
 * pages}（ページの一覧。見開きの片面を1ページとし、各ページは額縁型のポートフォリオ単位の設定と同じ構造（{@code frame}・{@code messages}・{@code
 * frameTemplateNo}。{@link FrameTemplateSettingsPolicy}を参照）を持つ）・{@code
 * cover}（任意。表紙に適用した額縁。ページと同じ構造で、1つ目・2つ目のメッセージ枠には表示時にテーマ・説明文を入れる）・{@code
 * backCover}（任意。裏表紙に適用した額縁。ページと同じ構造）を持ち、 写真単位の設定は持たない。
 * 写真は表示順に、表紙の写真枠、先頭のページの写真枠、裏表紙の写真枠の順に1枚ずつ当てはめる（表紙・裏表紙が未設定の場合は、写真なしの既定の表紙・裏表紙を表示する）
 */
@Component
@RequiredArgsConstructor
public class AlbumTemplateSettingsPolicy {

  /** ポートフォリオ設定の項目名：ページのサイズ */
  public static final String KEY_PAGE_SIZE = "pageSize";

  /** ポートフォリオ設定の項目名：ページの一覧 */
  public static final String KEY_PAGES = "pages";

  /** ポートフォリオ設定の項目名：表紙 */
  public static final String KEY_COVER = "cover";

  /** ポートフォリオ設定の項目名：裏表紙 */
  public static final String KEY_BACK_COVER = "backCover";

  private static final Set<String> TEMPLATE_SETTING_KEYS =
      Set.of(KEY_PAGE_SIZE, KEY_PAGES, KEY_COVER, KEY_BACK_COVER);

  private static final Set<String> PAGE_SIZE_KEYS = Set.of("width", "height");

  /** ページのサイズの下限（mm。額縁のサイズの下限（{@link FrameDefinitionPolicy}）と一致させる） */
  private static final double PAGE_SIZE_MIN = 50;

  /** ページのサイズの上限（mm。額縁のサイズの上限（{@link FrameDefinitionPolicy}）と一致させる） */
  private static final double PAGE_SIZE_MAX = 3000;

  private final FrameTemplateSettingsPolicy frameTemplateSettingsPolicy;

  /**
   * ポートフォリオ単位の設定が妥当かどうかを判定する
   *
   * <p>未知の項目を含まず、ページのサイズが範囲内で、表紙・裏表紙（任意）が額縁型の設定として妥当で、ページの一覧が上限以下かつ各ページが額縁型の設定として
   * 妥当な場合に妥当とする。下書き保存時にも適用するため、ページが0件であることや、写真の枚数と写真枠の数の一致は問わない
   *
   * @param templateSettings ポートフォリオ単位の設定
   * @return 妥当な場合、true
   */
  public Boolean isValidTemplateSettings(TemplateSettings templateSettings) {
    if (!TEMPLATE_SETTING_KEYS.containsAll(templateSettings.keys())
        || !isValidPageSize(templateSettings.get(KEY_PAGE_SIZE))
        || !isValidCover(templateSettings.get(KEY_COVER))
        || !isValidCover(templateSettings.get(KEY_BACK_COVER))) {
      return false;
    }
    Object pages = templateSettings.get(KEY_PAGES);
    if (pages == null) {
      return true;
    }
    if (!(pages instanceof List<?> pageList) || pageList.size() > Consts.ALBUM_PAGE_MAX_SIZE) {
      return false;
    }
    return pageList.stream()
        .allMatch(page ->
            page instanceof Map<?, ?> pageMap
                && frameTemplateSettingsPolicy.isValidTemplateSettings(toPageSettings(pageMap)));
  }

  /**
   * 写真単位の設定が妥当かどうかを判定する
   *
   * <p>アルバム型は写真単位の設定を持たないため、空の場合だけを妥当とする
   *
   * @param photoSettings 写真単位の設定
   * @return 妥当な場合、true
   */
  public Boolean isValidPhotoSettings(TemplateSettings photoSettings) {
    return photoSettings.keys().isEmpty();
  }

  /**
   * ポートフォリオ単位の設定と写真枚数から、公開できる状態かどうかを判定する
   *
   * <p>ページが1件以上あり、表紙・全ページ・裏表紙の写真枠の数の合計と、ポートフォリオに設定した写真の枚数が一致する場合に公開できる
   * （過不足があると、空いた写真枠やどのページにも収まらない写真が生じるため）
   *
   * @param templateSettings ポートフォリオ単位の設定
   * @param photoCount ポートフォリオに設定した写真の枚数
   * @return 設定が妥当で、ページが1件以上あり、表紙・ページ・裏表紙の写真枠の数の合計と写真の枚数が一致する場合、true
   */
  public Boolean isPublishable(TemplateSettings templateSettings, PhotoCount photoCount) {
    if (photoCount.value() == 0 || !isValidTemplateSettings(templateSettings)) {
      return false;
    }
    List<TemplateSettings> pages = pagesOf(templateSettings);
    if (pages.isEmpty()) {
      return false;
    }
    int slotCount =
        countCoverSlots(templateSettings.get(KEY_COVER))
            + pages.stream().mapToInt(frameTemplateSettingsPolicy::countSlots).sum()
            + countCoverSlots(templateSettings.get(KEY_BACK_COVER));
    return slotCount == photoCount.value();
  }

  /**
   * 写真単位の設定が、公開できる状態かどうかを判定する
   *
   * <p>アルバム型は写真単位の設定を持たないため、常に公開できる
   *
   * @param photoSettings 写真単位の設定
   * @return 常にtrue
   */
  public Boolean isPublishablePhotoSettings(TemplateSettings photoSettings) {
    return true;
  }

  /**
   * 表紙・裏表紙が妥当かどうかを判定する（未設定は既定の表紙・裏表紙を表示するため妥当とする）
   *
   * @param cover 表紙・裏表紙の設定
   * @return 未設定、または額縁型の設定として妥当な場合、true
   */
  private boolean isValidCover(Object cover) {
    if (cover == null) {
      return true;
    }
    return cover instanceof Map<?, ?> coverMap
        && frameTemplateSettingsPolicy.isValidTemplateSettings(toPageSettings(coverMap));
  }

  /**
   * 表紙・裏表紙の写真枠の数を取得する（妥当と判定済みの設定であること）
   *
   * @param cover 表紙・裏表紙の設定
   * @return 写真枠の数。未設定の場合は0
   */
  private int countCoverSlots(Object cover) {
    return cover instanceof Map<?, ?> coverMap
        ? frameTemplateSettingsPolicy.countSlots(toPageSettings(coverMap))
        : 0;
  }

  private boolean isValidPageSize(Object pageSize) {
    if (!(pageSize instanceof Map<?, ?> sizeMap) || !PAGE_SIZE_KEYS.equals(sizeMap.keySet())) {
      return false;
    }
    return isNumberWithin(sizeMap.get("width")) && isNumberWithin(sizeMap.get("height"));
  }

  private boolean isNumberWithin(Object value) {
    if (!(value instanceof Number number)) {
      return false;
    }
    double doubleValue = number.doubleValue();
    return Double.isFinite(doubleValue)
        && doubleValue >= PAGE_SIZE_MIN
        && doubleValue <= PAGE_SIZE_MAX;
  }

  /**
   * ページの一覧を、ページごとの額縁型の設定として取得する（妥当と判定済みの設定であること）
   *
   * @param templateSettings ポートフォリオ単位の設定
   * @return ページの順に並べた、ページごとの設定。ページの一覧が未設定の場合は空
   */
  private List<TemplateSettings> pagesOf(TemplateSettings templateSettings) {
    if (!(templateSettings.get(KEY_PAGES) instanceof List<?> pageList)) {
      return List.of();
    }
    return pageList.stream().map(page -> toPageSettings((Map<?, ?>) page)).toList();
  }

  @SuppressWarnings("unchecked")
  private TemplateSettings toPageSettings(Map<?, ?> pageMap) {
    // TemplateSettingsが保持するマップのキーは文字列に正規化済み
    return new TemplateSettings((Map<String, Object>) pageMap);
  }
}

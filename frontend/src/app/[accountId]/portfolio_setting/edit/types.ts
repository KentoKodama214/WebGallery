import type { PortfolioTemplateKbn } from "@/lib/api/client";

/** 編集中のポートフォリオに設定した写真 */
export interface SelectedPhoto {
  /** 写真番号 */
  photoNo: number;
  /** 画像URL（署名付きURL） */
  imageFilePath: string;
  /** 一覧・プレビューで表示する写真の名前 */
  label: string;
  /** 向き区分（vertical / horizontal / square / none）。写真選択ダイアログの枠の縦横比に使う */
  directionKbn: string;
  /** 写真単位のテンプレート設定（テンプレートを切り替えても入力値を保持するため、全テンプレートの項目を持つ） */
  settings: PhotoSettingValues;
  /** 管理者により非公開にされた写真か（写真選択ダイアログでは選べないため、保存済みの写真でのみtrueになりうる） */
  isHiddenByAdmin?: boolean;
  /** 撮影場所（緯度・経度）が登録されているか（地図型で地図に表示できるかの判定に使う） */
  hasLocation?: boolean;
  /** 位置情報を公開しているか（地図型で地図に表示できるかの判定に使う） */
  isLocationPublic?: boolean;
}

/** 地図型で、撮影場所（緯度・経度）が登録されていない写真の警告 */
export const MAP_NO_LOCATION_WARNING = "緯度・経度が登録されていないため、地図に表示されません";

/** 地図型で、位置情報を非公開にしている写真の警告 */
export const MAP_LOCATION_PRIVATE_WARNING = "位置情報を非公開にしているため、地図に表示されません";

/** 地図型で、地図に表示できる写真が1枚もない場合の、公開時のエラー */
export const MAP_NO_MAPPABLE_PHOTO_ERROR =
  "地図に表示できる写真（緯度・経度が登録され、位置情報を公開している写真）がないため公開できません";

/**
 * 地図型で、写真が地図に表示されない理由の警告を返す
 *
 * @param photo 編集中のポートフォリオに設定した写真
 * @returns 地図に表示されない場合は警告の文言、表示される場合は null
 */
export function mapLocationWarning(
  photo: Pick<SelectedPhoto, "hasLocation" | "isLocationPublic">
): string | null {
  if (!photo.hasLocation) return MAP_NO_LOCATION_WARNING;
  if (!photo.isLocationPublic) return MAP_LOCATION_PRIVATE_WARNING;
  return null;
}

/** 管理者により非公開にされた写真であることの表示名 */
export const HIDDEN_BY_ADMIN_LABEL = "管理者により非公開";

/** 管理者により非公開にされた写真が含まれる場合のエラー（外すまで保存できない） */
export const HIDDEN_BY_ADMIN_PHOTO_ERROR =
  "管理者により非公開にされた写真が含まれています。外してから保存してください";

/** 管理者により非公開にされた写真が含まれる場合の、公開時のエラー（外して保存するまで公開できない） */
export const HIDDEN_BY_ADMIN_PUBLISH_ERROR =
  "管理者により非公開にされた写真が含まれています。外して保存してから公開してください";

/** 写真単位のテンプレート設定の入力値 */
export interface PhotoSettingValues {
  /** フィーチャー型：テーマ */
  theme: string;
  /** フィーチャー型：サブテーマ */
  subTheme: string;
  /** フィーチャー型：説明 */
  description: string;
}

/** 未入力の写真単位の設定 */
export const EMPTY_PHOTO_SETTINGS: PhotoSettingValues = {
  theme: "",
  subTheme: "",
  description: "",
};

/** テンプレートごとに送信する写真単位の設定項目（バックエンドは未知の項目を受け付けない） */
export const PHOTO_SETTING_KEYS: Record<PortfolioTemplateKbn, (keyof PhotoSettingValues)[]> = {
  feature: ["theme", "subTheme", "description"],
  // グリッド型・額縁型・アルバム型・地図型は写真単位の設定を持たない
  grid: [],
  frame: [],
  album: [],
  map: [],
};

/** グリッド型の行パターンごとの1行あたりの写真枚数（テンプレート一覧APIの取得前・取得失敗時にも使う） */
export const GRID_ROW_PATTERN_PHOTO_COUNT: Record<string, number> = {
  TWO_EQUAL: 2,
  THREE_EQUAL: 3,
  WIDE_NARROW: 2,
  NARROW_WIDE: 2,
};

/** グリッド型の行パターンの表示名（テンプレート一覧APIの取得前・取得失敗時にも使う） */
export const GRID_ROW_PATTERN_LABELS: Record<string, string> = {
  TWO_EQUAL: "2枚均等",
  THREE_EQUAL: "3枚均等",
  WIDE_NARROW: "横長1枚+縦長1枚（縦長が右）",
  NARROW_WIDE: "縦長1枚+横長1枚（縦長が左）",
};

/** グリッド型の行の、1枠あたりの横幅の比率（flex）と縦横比 */
export interface GridRowCell {
  /** 行内での横幅の比率 */
  flex: number;
  /** 縦横比（CSS の aspect-ratio） */
  aspectRatio: string;
}

/**
 * グリッド型の行パターンごとの、各枠の横幅の比率と縦横比
 *
 * 横長1枚+縦長1枚は横幅を2:1に分け、横長を3:2・縦長を3:4にすると高さが揃う
 */
export const GRID_ROW_PATTERN_CELLS: Record<string, GridRowCell[]> = {
  TWO_EQUAL: [
    { flex: 1, aspectRatio: "1 / 1" },
    { flex: 1, aspectRatio: "1 / 1" },
  ],
  THREE_EQUAL: [
    { flex: 1, aspectRatio: "1 / 1" },
    { flex: 1, aspectRatio: "1 / 1" },
    { flex: 1, aspectRatio: "1 / 1" },
  ],
  WIDE_NARROW: [
    { flex: 2, aspectRatio: "3 / 2" },
    { flex: 1, aspectRatio: "3 / 4" },
  ],
  NARROW_WIDE: [
    { flex: 1, aspectRatio: "3 / 4" },
    { flex: 2, aspectRatio: "3 / 2" },
  ],
};

/** 向き区分ごとの写真の枠の縦横比 */
export const DIRECTION_ASPECT_RATIOS: Record<string, string> = {
  vertical: "3 / 4",
  horizontal: "4 / 3",
  square: "1 / 1",
};

/** 向きが未設定の写真の枠の縦横比 */
export const DEFAULT_ASPECT_RATIO = "1 / 1";

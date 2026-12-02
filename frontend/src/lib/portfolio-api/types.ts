/**
 * portfolio-api（公開ページ向けのポートフォリオ表示API。GraphQL）のレスポンスの型
 *
 * スキーマの正本は `portfolio-api/graph/schema.graphqls`。スキーマを変更した場合は、
 * ここと `queries.ts` のクエリを合わせて更新すること。
 */

/** 写真の向き */
export type PhotoDirection = "VERTICAL" | "HORIZONTAL" | "SQUARE" | "NONE";

/** ポートフォリオのテンプレート */
export type PortfolioTemplate = "FEATURE" | "GRID" | "FRAME" | "ALBUM" | "MAP";

/** グリッド型の行パターン */
export type GridRowPattern = "TWO_EQUAL" | "THREE_EQUAL" | "WIDE_NARROW" | "NARROW_WIDE";

/** 写真 */
export interface PublicPhoto {
  photoNo: number;
  /** 画像の署名付きURL（有効期限あり） */
  url: string;
  japaneseTitle: string;
  englishTitle: string;
  direction: PhotoDirection;
}

/** タグ */
export interface PublicTag {
  japaneseName: string;
  englishName: string;
}

/** 公開中のポートフォリオ一覧の1件分 */
export interface PublicPortfolioSummary {
  portfolioNo: number;
  theme: string;
  description: string;
  template: PortfolioTemplate;
  tags: PublicTag[];
  coverPhoto: PublicPhoto | null;
  photoCount: number;
  updatedAt: string;
}

/** 公開中のポートフォリオ一覧の1ページ分 */
export interface PublicPortfolioSummaryPage {
  /** 表示順のポートフォリオ */
  portfolios: PublicPortfolioSummary[];
  /** 続きのポートフォリオがあるかどうか */
  hasNext: boolean;
}

/** フィーチャー型のレイアウト */
export interface FeatureLayout {
  __typename: "FeatureLayout";
  sections: {
    photo: PublicPhoto;
    theme: string;
    subTheme: string;
    description: string;
  }[];
}

/** グリッド型のレイアウト */
export interface GridLayout {
  __typename: "GridLayout";
  rows: {
    pattern: GridRowPattern;
    /** 左から順の写真の枠（管理者により非公開にされた写真の枠は photo が null） */
    photos: { photo: PublicPhoto | null }[];
  }[];
}

/** 額縁型のメッセージ枠のフォント */
export type FrameFontFamily = "GOTHIC" | "MINCHO" | "MARU" | "HANDWRITING" | "SERIF" | "SCRIPT";

/** 額縁型のメッセージ枠の揃え */
export type FrameTextAlign = "LEFT" | "CENTER" | "RIGHT";

/** 額縁型のレイアウト（サイズ・位置・大きさ・太さ・文字サイズは実寸の mm。写真枠・メッセージ枠の位置は台紙の左上からの距離） */
export interface FrameLayout {
  __typename: "FrameLayout";
  /** 額縁の横幅（mm） */
  width: number;
  /** 額縁の縦幅（mm） */
  height: number;
  backgroundColor: string;
  borderColor: string;
  borderWidth: number;
  /** 額縁に影を付けるかどうか */
  shadow: boolean;
  /** 写真枠（管理者により非公開にされた写真の枠は photo が null） */
  slots: {
    x: number;
    y: number;
    width: number;
    height: number;
    rotation: number;
    borderColor: string;
    borderWidth: number;
    shadow: boolean;
    photo: PublicPhoto | null;
  }[];
  /** 文面を入力したメッセージ枠 */
  texts: {
    x: number;
    y: number;
    width: number;
    rotation: number;
    fontFamily: FrameFontFamily;
    fontSize: number;
    color: string;
    align: FrameTextAlign;
    bold: boolean;
    italic: boolean;
    text: string;
  }[];
}

/** アルバム型のページに当てはめた額縁（額縁型のレイアウトと同じ項目を持つ） */
export type AlbumPageFrame = Omit<FrameLayout, "__typename">;

/** アルバム型のレイアウト（ページは見開きの片面を1ページと数える。サイズは実寸の mm） */
export interface AlbumLayout {
  __typename: "AlbumLayout";
  /** ページの横幅（mm。全ページ共通） */
  pageWidth: number;
  /** ページの縦幅（mm。全ページ共通） */
  pageHeight: number;
  /** 表紙に適用した額縁（未設定の場合は null。1つ目・2つ目のメッセージ枠はテーマ・説明文） */
  cover: { frame: AlbumPageFrame } | null;
  /** ページの順のページ（写真は表示順に、先頭のページの写真枠から順に当てはめたもの） */
  pages: { frame: AlbumPageFrame }[];
  /** 裏表紙に適用した額縁（未設定の場合は null。写真は最後のページの続きから当てはめたもの） */
  backCover: { frame: AlbumPageFrame } | null;
}

/** 地図型のピン（同じ撮影地点の写真をまとめたもの） */
export interface MapPin {
  /** 緯度 */
  latitude: number;
  /** 経度 */
  longitude: number;
  /** 撮影場所の表示名 */
  locationName: string;
  /** ピンを選んだときに見せる写真（表示順） */
  photos: MapPhoto[];
}

/** 地図型のピンを選んだときに見せる写真（撮影日時・キャプションも表示する） */
export interface MapPhoto extends PublicPhoto {
  /** 撮影日時（ISO 8601。日本時間のオフセット付き） */
  photoAt: string;
  /** キャプション（未設定の場合は空文字） */
  caption: string;
}

/** 地図型のレイアウト（撮影場所が登録され、位置情報を公開している写真だけをピンとして持つ） */
export interface MapLayout {
  __typename: "MapLayout";
  /** 撮影地点ごとのピン（地点の先頭の写真の表示順）。表示できる写真がない場合は空 */
  pins: MapPin[];
}

/** テンプレートごとのレイアウト（`__typename` で判別する） */
export type PortfolioLayout = FeatureLayout | GridLayout | FrameLayout | AlbumLayout | MapLayout;

/** 公開中のポートフォリオ */
export interface PublicPortfolio {
  portfolioNo: number;
  theme: string;
  description: string;
  template: PortfolioTemplate;
  tags: PublicTag[];
  updatedAt: string;
  layout: PortfolioLayout;
}

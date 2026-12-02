// Package domain は、公開ページに表示するポートフォリオのドメインモデルと、
// テンプレートごとのレイアウトを組み立てるルールを定義する。外部ライブラリに依存しない。
package domain

import "time"

// TemplateKbn はポートフォリオのテンプレート区分（DB の photo.portfolio_template_enum の値）。
type TemplateKbn string

const (
	// TemplateFeature はフィーチャー型（写真ごとにテーマ・サブテーマ・説明を持つセクションを縦に並べる）。
	TemplateFeature TemplateKbn = "feature"
	// TemplateGrid はグリッド型（1行に2〜3枚の写真を組み合わせて並べる）。
	TemplateGrid TemplateKbn = "grid"
	// TemplateFrame は額縁型（アカウントで作成した額縁テンプレートの写真枠に写真を当てはめて1枚の組写真にする）。
	TemplateFrame TemplateKbn = "frame"
	// TemplateAlbum はアルバム型（額縁テンプレートを1ページずつ当てはめたページを見開きで捲って見せる）。
	TemplateAlbum TemplateKbn = "album"
	// TemplateMap は地図型（写真に登録された撮影場所をもとに日本地図上にピンを立て、ピンを選ぶと写真を見せる）。
	TemplateMap TemplateKbn = "map"
)

// Direction は写真の向き（DB の photo.direction_enum の値）。
type Direction string

const (
	DirectionVertical   Direction = "vertical"
	DirectionHorizontal Direction = "horizontal"
	DirectionSquare     Direction = "square"
	DirectionNone       Direction = "none"
)

// Photo は公開ページに表示する写真。
type Photo struct {
	// PhotoNo は写真番号（photo_mst.photo_no）。
	PhotoNo int64
	// ImageFilePath は S3 のオブジェクトキー。公開ページへは URL（署名付き）だけを渡す。
	ImageFilePath string
	// URL は ImageFilePath から発行した署名付きURL（ユースケース層で設定する）。
	URL string
	// JapaneseTitle は写真の日本語タイトル（photo_mst.photo_japanese_title）。
	JapaneseTitle string
	// EnglishTitle は写真の英語タイトル（photo_mst.photo_english_title）。
	EnglishTitle string
	// Direction は写真の向き（photo_mst.direction_kbn）。
	Direction Direction
	// PhotoAt は撮影日時（photo_mst.photo_at。日本時間）。
	PhotoAt time.Time
	// Caption は写真のキャプション（photo_mst.caption）。
	Caption string
}

// PortfolioPhoto はポートフォリオに設定した写真と、写真単位のテンプレート設定。
type PortfolioPhoto struct {
	// Photo はポートフォリオに設定した写真。
	Photo Photo
	// DisplayOrder はポートフォリオ内の表示順（portfolio_photo.display_order。小さいほど先に表示する）。
	DisplayOrder int
	// Settings は写真単位のテンプレート設定（portfolio_photo.photo_settings の JSON）。
	Settings map[string]any
	// HiddenByAdmin は管理者により非公開にされた写真かどうか（photo_mst.is_hidden_by_admin）。
	// true の場合、公開ページには写真を出さないため、Photo は写真番号以外を持たない。
	HiddenByAdmin bool
	// Location は写真の撮影場所。撮影場所が未登録・位置情報が非公開・公開中の地図型のポートフォリオに
	// 設定されていない写真は nil（DB のビュー photo.portfolio_photo_location が返す写真だけが持つ）。
	Location *Location
}

// Location は写真の撮影場所。
type Location struct {
	// Latitude は緯度（location_mst.latitude）。
	Latitude float64
	// Longitude は経度（location_mst.longitude）。
	Longitude float64
	// Name は撮影場所の表示名（location_mst.display_name）。
	Name string
}

// Tag はポートフォリオのタグ。
type Tag struct {
	// JapaneseName はタグの日本語名（portfolio_tag_mst.tag_japanese_name）。
	JapaneseName string
	// EnglishName はタグの英語名（portfolio_tag_mst.tag_english_name）。
	EnglishName string
}

// Portfolio は公開中のポートフォリオ。
type Portfolio struct {
	// AccountNo はポートフォリオを所有するアカウントのアカウント番号。
	AccountNo int64
	// PortfolioNo はポートフォリオ番号（アカウント番号との組で一意）。
	PortfolioNo int64
	// Theme はポートフォリオのテーマ（一覧・詳細の見出し）。
	Theme string
	// Description はポートフォリオの説明文。
	Description string
	// Template は表示に使うテンプレート。Layout の具象型はこの値で決まる。
	Template TemplateKbn
	// TemplateSettings はポートフォリオ単位のテンプレート設定（portfolio_mst.template_settings の JSON）。
	TemplateSettings map[string]any
	// UpdatedAt はポートフォリオの最終更新日時。
	UpdatedAt time.Time
	// Photos は表示順に並べた写真（削除済みの写真は含まない。管理者により非公開にされた写真は、
	// グリッド型で行の構成を保つため HiddenByAdmin を立てて含める）。
	Photos []PortfolioPhoto
	// Tags はタグ番号順に並べたタグ（タグがない場合は空のスライス）。
	Tags []Tag
}

// PortfolioSummary は公開中のポートフォリオ一覧の1件分。
type PortfolioSummary struct {
	// PortfolioNo はポートフォリオ番号（アカウント番号との組で一意）。
	PortfolioNo int64
	// Theme はポートフォリオのテーマ。
	Theme string
	// Description はポートフォリオの説明文。
	Description string
	// Template は表示に使うテンプレート。
	Template TemplateKbn
	// UpdatedAt はポートフォリオの最終更新日時。
	UpdatedAt time.Time
	// Tags はタグ番号順に並べたタグ（タグがない場合は空のスライス）。
	Tags []Tag
	// PhotoCount はポートフォリオに設定した写真の枚数（削除済みの写真は数えない）。
	PhotoCount int
	// CoverPhoto は表示順の先頭の写真。写真が1枚もない場合は nil。
	CoverPhoto *Photo
}

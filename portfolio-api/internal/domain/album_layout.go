package domain

import "math"

// AlbumLayout はアルバム型のレイアウト（額縁定義を1ページずつ当てはめたページを、見開きで捲って見せる）。
//
// ページは見開きの片面を1ページと数える。ページのサイズは全ページ共通で、各ページの額縁はページの中に縦横比を保って収めて表示する。
type AlbumLayout struct {
	// PageWidth はページの横幅（mm）。
	PageWidth float64
	// PageHeight はページの縦幅（mm）。
	PageHeight float64
	// Pages はページの順に並べたページ。
	Pages []AlbumPage
}

// AlbumPage はアルバム型のページ。
type AlbumPage struct {
	// Frame はページに当てはめた額縁のレイアウト。
	Frame FrameLayout
}

// ポートフォリオ単位の設定の項目名（Java 側の AlbumTemplateSettingsPolicy と一致させる）
const (
	settingPageSize = "pageSize"
	settingPages    = "pages"
)

// アルバム型の既定値・上限（Java 側の Consts・AlbumTemplateSettingsPolicy と一致させる）
const (
	// defaultPageWidth・defaultPageHeight はページのサイズが未設定・不正な場合の値（A4縦）。
	defaultPageWidth  = 210.0
	defaultPageHeight = 297.0
	// albumPageMax は1つのアルバムのページ数の上限。
	albumPageMax = 100
)

// buildAlbumLayout はアルバム型のレイアウトを組み立てる。
//
// 公開中のポートフォリオは Java 側で設定を検証済みで、全ページの写真枠の数の合計と写真の枚数も一致しているが、
// 表示側でも設定の不整合で処理が止まらないよう防御的に組み立てる（ページのサイズは未設定・不正な値は既定値にし、
// 範囲外の値は範囲内に収める。上限を超えるページは表示しない）。
// 写真は表示順に、先頭のページの写真枠から順に1枚ずつ割り当てる。各ページの組み立て方は buildFrame と同じ
// （管理者により非公開にされた写真の枠・写真が足りない枠は空き枠にし、後ろの写真を詰めない）。
//
// 引数:
//   - p: アルバム型のポートフォリオ
//
// 戻り値:
//   - ページの順にページを並べたレイアウト（ページの一覧が未設定の場合はページなし）
func buildAlbumLayout(p Portfolio) AlbumLayout {
	size, _ := p.TemplateSettings[settingPageSize].(map[string]any)
	layout := AlbumLayout{
		PageWidth:  math.Min(math.Max(positiveNumberSetting(size, frameWidth, defaultPageWidth), frameSizeMin), frameSizeMax),
		PageHeight: math.Min(math.Max(positiveNumberSetting(size, frameHeight, defaultPageHeight), frameSizeMin), frameSizeMax),
		Pages:      make([]AlbumPage, 0),
	}

	pages := objectList(p.TemplateSettings[settingPages])
	if len(pages) > albumPageMax {
		pages = pages[:albumPageMax]
	}
	cursor := 0
	for _, page := range pages {
		var photos []PortfolioPhoto
		if cursor < len(p.Photos) {
			photos = p.Photos[cursor:]
		}
		frame := buildFrame(page, photos)
		layout.Pages = append(layout.Pages, AlbumPage{Frame: frame})
		cursor += len(frame.Slots)
	}
	return layout
}

// isLayout は AlbumLayout を Layout として扱えるようにするためのマーカー。
func (AlbumLayout) isLayout() {}

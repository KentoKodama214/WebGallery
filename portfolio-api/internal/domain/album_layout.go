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
	// Cover は表紙に適用した額縁（未設定の場合は nil。画面は写真なしの既定の表紙を表示する）。
	Cover *AlbumPage
	// Pages はページの順に並べたページ。
	Pages []AlbumPage
	// BackCover は裏表紙に適用した額縁（未設定の場合は nil。画面は写真なしの既定の裏表紙を表示する）。
	BackCover *AlbumPage
}

// AlbumPage はアルバム型のページ。
type AlbumPage struct {
	// Frame はページに当てはめた額縁のレイアウト。
	Frame FrameLayout
}

// ポートフォリオ単位の設定の項目名（Java 側の AlbumTemplateSettingsPolicy と一致させる）
const (
	settingPageSize  = "pageSize"
	settingPages     = "pages"
	settingCover     = "cover"
	settingBackCover = "backCover"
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
// 写真は表示順に、表紙の写真枠（表紙を設定した場合）、先頭のページの写真枠、裏表紙の写真枠（裏表紙を設定した場合）の順に
// 1枚ずつ割り当てる。表紙・各ページ・裏表紙の組み立て方は
// buildFrame と同じ（管理者により非公開にされた写真の枠・写真が足りない枠は空き枠にし、後ろの写真を詰めない）。
// 表紙の1つ目・2つ目のメッセージ枠には、保存した文面ではなくポートフォリオのテーマ・説明文を入れる（空の場合は表示しない）。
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

	cursor := 0
	// photosFrom は、まだ割り当てていない写真を返す
	photosFrom := func(cursor int) []PortfolioPhoto {
		if cursor < len(p.Photos) {
			return p.Photos[cursor:]
		}
		return nil
	}

	if cover, ok := p.TemplateSettings[settingCover].(map[string]any); ok {
		frame := buildFrame(withCoverMessages(cover, p.Theme, p.Description), photosFrom(cursor))
		layout.Cover = &AlbumPage{Frame: frame}
		cursor += len(frame.Slots)
	}

	pages := objectList(p.TemplateSettings[settingPages])
	if len(pages) > albumPageMax {
		pages = pages[:albumPageMax]
	}
	for _, page := range pages {
		frame := buildFrame(page, photosFrom(cursor))
		layout.Pages = append(layout.Pages, AlbumPage{Frame: frame})
		cursor += len(frame.Slots)
	}

	if backCover, ok := p.TemplateSettings[settingBackCover].(map[string]any); ok {
		layout.BackCover = &AlbumPage{Frame: buildFrame(backCover, photosFrom(cursor))}
	}
	return layout
}

// withCoverMessages は、表紙の設定のうち1つ目・2つ目のメッセージ枠の文面をテーマ・説明文に置き換えた設定を返す。
//
// 3つ目以降のメッセージ枠は、保存した文面をそのまま使う。元の設定は変更しない。
//
// 引数:
//   - cover: 表紙の設定（frame・messages）
//   - theme: ポートフォリオのテーマ
//   - description: ポートフォリオの説明文
//
// 戻り値:
//   - 文面を置き換えた表紙の設定
func withCoverMessages(cover map[string]any, theme, description string) map[string]any {
	saved, _ := cover[settingMessages].([]any)
	messages := []any{theme, description}
	if len(saved) > len(messages) {
		messages = append(messages, saved[len(messages):]...)
	}
	result := make(map[string]any, len(cover))
	for key, value := range cover {
		result[key] = value
	}
	result[settingMessages] = messages
	return result
}

// isLayout は AlbumLayout を Layout として扱えるようにするためのマーカー。
func (AlbumLayout) isLayout() {}

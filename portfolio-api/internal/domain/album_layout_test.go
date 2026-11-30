package domain

import "testing"

// albumPage はアルバム型のページの設定（額縁型と同じ構造）を作る。
//
// 引数:
//   - slotCount: 写真枠の数
//   - messages: メッセージ枠ごとの文面（指定した数だけメッセージ枠を作る）
//
// 戻り値:
//   - frame・messages を持つページの設定
func albumPage(slotCount int, messages ...any) map[string]any {
	slots := make([]any, 0, slotCount)
	for i := 0; i < slotCount; i++ {
		slots = append(slots, map[string]any{"x": float64(i * 40), "y": 0.0, "width": 30.0, "height": 30.0})
	}
	texts := make([]any, 0, len(messages))
	for range messages {
		texts = append(texts, map[string]any{"x": 0.0, "y": 100.0, "width": 100.0, "fontFamily": "mincho", "fontSize": 5.0})
	}
	return frameSettings(map[string]any{
		"size":  map[string]any{"width": 148.0, "height": 210.0},
		"slots": slots,
		"texts": texts,
	}, messages...)
}

// TestBuildLayout_Album は、アルバム型のポートフォリオから、ページのサイズとページの順のページが組み立てられ、
// 写真が表示順に先頭のページの写真枠から順に割り当てられ、ページごとにメッセージの文面が設定されることを検証する。
func TestBuildLayout_Album(t *testing.T) {
	p := Portfolio{
		Template: TemplateAlbum,
		TemplateSettings: map[string]any{
			"pageSize": map[string]any{"width": 148.0, "height": 210.0},
			"pages":    []any{albumPage(2, "1ページ目"), albumPage(0), albumPage(1, "")},
		},
		Photos: portfolioPhotos(map[string]any{}, map[string]any{}, map[string]any{}),
	}

	layout, err := BuildLayout(p)
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	album, ok := layout.(AlbumLayout)
	if !ok {
		t.Fatalf("layout = %T, want AlbumLayout", layout)
	}
	if album.PageWidth != 148 || album.PageHeight != 210 {
		t.Errorf("page size = %vx%v, want 148x210", album.PageWidth, album.PageHeight)
	}
	if len(album.Pages) != 3 {
		t.Fatalf("pages = %d, want 3", len(album.Pages))
	}
	first, second, third := album.Pages[0].Frame, album.Pages[1].Frame, album.Pages[2].Frame
	if len(first.Slots) != 2 || first.Slots[0].Photo.PhotoNo != 1 || first.Slots[1].Photo.PhotoNo != 2 {
		t.Errorf("first page slots = %+v, want photos [1 2]", first.Slots)
	}
	if len(first.Texts) != 1 || first.Texts[0].Text != "1ページ目" {
		t.Errorf("first page texts = %+v, want [1ページ目]", first.Texts)
	}
	// 写真枠のないページは写真を使わず、次のページへ続きの写真を割り当てる
	if len(second.Slots) != 0 {
		t.Errorf("second page slots = %+v, want none", second.Slots)
	}
	if len(third.Slots) != 1 || third.Slots[0].Photo.PhotoNo != 3 {
		t.Errorf("third page slots = %+v, want photos [3]", third.Slots)
	}
	// 文面が空のメッセージ枠は表示しない
	if len(third.Texts) != 0 {
		t.Errorf("third page texts = %+v, want none", third.Texts)
	}
}

// TestBuildLayout_AlbumPhotoAssignment は、アルバム型で、管理者により非公開にされた写真の枠・写真が足りない枠を空き枠
// （Photo が nil）にし、後ろの写真を詰めないこと、写真枠より多い写真は表示しないことを検証する。
func TestBuildLayout_AlbumPhotoAssignment(t *testing.T) {
	settings := map[string]any{
		"pageSize": map[string]any{"width": 148.0, "height": 210.0},
		"pages":    []any{albumPage(2), albumPage(2)},
	}

	t.Run("管理者により非公開にされた写真の枠は空き枠にし、後ろの写真を詰めない", func(t *testing.T) {
		photos := portfolioPhotos(map[string]any{}, map[string]any{}, map[string]any{}, map[string]any{})
		photos[1].HiddenByAdmin = true
		album := buildAlbumLayout(Portfolio{Template: TemplateAlbum, TemplateSettings: settings, Photos: photos})

		first, second := album.Pages[0].Frame.Slots, album.Pages[1].Frame.Slots
		if first[0].Photo.PhotoNo != 1 || first[1].Photo != nil || second[0].Photo.PhotoNo != 3 || second[1].Photo.PhotoNo != 4 {
			t.Errorf("slot photos = %+v %+v, want [1 nil] [3 4]", first, second)
		}
	})

	t.Run("写真が足りない枠は空き枠にし、写真枠より多い写真は表示しない", func(t *testing.T) {
		short := buildAlbumLayout(Portfolio{Template: TemplateAlbum, TemplateSettings: settings,
			Photos: portfolioPhotos(map[string]any{}, map[string]any{}, map[string]any{})})
		if short.Pages[1].Frame.Slots[0].Photo.PhotoNo != 3 || short.Pages[1].Frame.Slots[1].Photo != nil {
			t.Errorf("second page slots = %+v, want [3 nil]", short.Pages[1].Frame.Slots)
		}

		extra := buildAlbumLayout(Portfolio{Template: TemplateAlbum, TemplateSettings: settings,
			Photos: portfolioPhotos(map[string]any{}, map[string]any{}, map[string]any{}, map[string]any{}, map[string]any{})})
		if extra.Pages[1].Frame.Slots[1].Photo.PhotoNo != 4 {
			t.Errorf("second page slots = %+v, want [3 4]", extra.Pages[1].Frame.Slots)
		}
	})
}

// TestBuildLayout_AlbumDefensive は、アルバム型で、ページのサイズが未設定・範囲外の場合は既定値・範囲内の値にし、
// ページの一覧が未設定の場合はページなし、上限を超えるページは表示しないことを検証する。
func TestBuildLayout_AlbumDefensive(t *testing.T) {
	t.Run("ページのサイズ・ページの一覧が未設定の場合は既定値（A4縦）・ページなしにする", func(t *testing.T) {
		album := buildAlbumLayout(Portfolio{Template: TemplateAlbum, TemplateSettings: map[string]any{}})
		if album.PageWidth != defaultPageWidth || album.PageHeight != defaultPageHeight || len(album.Pages) != 0 {
			t.Errorf("album = %+v, want default size without pages", album)
		}
	})

	t.Run("範囲外のページのサイズは範囲内に収める", func(t *testing.T) {
		album := buildAlbumLayout(Portfolio{Template: TemplateAlbum, TemplateSettings: map[string]any{
			"pageSize": map[string]any{"width": 10.0, "height": 5000.0},
		}})
		if album.PageWidth != frameSizeMin || album.PageHeight != frameSizeMax {
			t.Errorf("page size = %vx%v, want %vx%v", album.PageWidth, album.PageHeight, frameSizeMin, frameSizeMax)
		}
	})

	t.Run("上限（100ページ）を超えるページは表示しない", func(t *testing.T) {
		pages := make([]any, 0, albumPageMax+1)
		for i := 0; i <= albumPageMax; i++ {
			pages = append(pages, albumPage(1))
		}
		album := buildAlbumLayout(Portfolio{Template: TemplateAlbum, TemplateSettings: map[string]any{"pages": pages}})
		if len(album.Pages) != albumPageMax {
			t.Errorf("pages = %d, want %d", len(album.Pages), albumPageMax)
		}
	})
}

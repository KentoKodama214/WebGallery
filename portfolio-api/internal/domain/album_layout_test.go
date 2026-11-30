package domain

import (
	"reflect"
	"testing"
)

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

// TestBuildLayout_AlbumCover は、アルバム型で表紙に額縁を適用した場合、写真を表示順の先頭から表紙の写真枠へ割り当て、
// 続きの写真を1ページ目から割り当てること、表紙の1つ目・2つ目のメッセージ枠にテーマ・説明文を入れ、3つ目以降は保存した文面を使うことを検証する。
// 表紙が未設定の場合は Cover を nil にすることも検証する。
func TestBuildLayout_AlbumCover(t *testing.T) {
	t.Run("表紙の写真枠から写真を割り当て、メッセージ枠にテーマ・説明文と保存した文面を入れる", func(t *testing.T) {
		p := Portfolio{
			Template:    TemplateAlbum,
			Theme:       "旅の記録",
			Description: "三日間の旅",
			TemplateSettings: map[string]any{
				"pageSize": map[string]any{"width": 148.0, "height": 210.0},
				// 保存した1つ目・2つ目の文面は使わない
				"cover": albumPage(1, "保存した文面1", "保存した文面2", "2025年 夏"),
				"pages": []any{albumPage(2)},
			},
			Photos: portfolioPhotos(map[string]any{}, map[string]any{}, map[string]any{}),
		}

		album := buildAlbumLayout(p)
		if album.Cover == nil {
			t.Fatal("cover = nil, want cover")
		}
		cover := album.Cover.Frame
		if len(cover.Slots) != 1 || cover.Slots[0].Photo.PhotoNo != 1 {
			t.Errorf("cover slots = %+v, want photos [1]", cover.Slots)
		}
		texts := make([]string, 0, len(cover.Texts))
		for _, text := range cover.Texts {
			texts = append(texts, text.Text)
		}
		if want := []string{"旅の記録", "三日間の旅", "2025年 夏"}; !reflect.DeepEqual(texts, want) {
			t.Errorf("cover texts = %v, want %v", texts, want)
		}
		page := album.Pages[0].Frame
		if len(page.Slots) != 2 || page.Slots[0].Photo.PhotoNo != 2 || page.Slots[1].Photo.PhotoNo != 3 {
			t.Errorf("first page slots = %+v, want photos [2 3]", page.Slots)
		}
	})

	t.Run("説明文が空の場合は、2つ目のメッセージ枠を表示しない", func(t *testing.T) {
		p := Portfolio{
			Template: TemplateAlbum,
			Theme:    "旅の記録",
			TemplateSettings: map[string]any{
				"cover": albumPage(0, "", ""),
				"pages": []any{albumPage(0)},
			},
		}

		cover := buildAlbumLayout(p).Cover.Frame
		if len(cover.Texts) != 1 || cover.Texts[0].Text != "旅の記録" {
			t.Errorf("cover texts = %+v, want [旅の記録]", cover.Texts)
		}
	})

	t.Run("表紙が未設定・オブジェクトでない場合は、表紙を nil にして1ページ目から写真を割り当てる", func(t *testing.T) {
		for _, cover := range []any{nil, "表紙"} {
			settings := map[string]any{"pages": []any{albumPage(1)}}
			if cover != nil {
				settings["cover"] = cover
			}
			album := buildAlbumLayout(Portfolio{Template: TemplateAlbum, TemplateSettings: settings,
				Photos: portfolioPhotos(map[string]any{})})
			if album.Cover != nil {
				t.Errorf("cover = %+v, want nil", album.Cover)
			}
			if album.Pages[0].Frame.Slots[0].Photo.PhotoNo != 1 {
				t.Errorf("first page photo = %+v, want photo 1", album.Pages[0].Frame.Slots[0].Photo)
			}
		}
	})
}

// TestBuildLayout_AlbumBackCover は、アルバム型で、裏表紙の写真枠に最後のページの続きから写真を割り当て、
// メッセージ枠に保存した文面を入れること、裏表紙が未設定の場合は nil にすることを検証する。
func TestBuildLayout_AlbumBackCover(t *testing.T) {
	t.Run("裏表紙の写真枠に最後のページの続きから写真を割り当て、メッセージ枠に保存した文面を入れる", func(t *testing.T) {
		p := Portfolio{
			Template:    TemplateAlbum,
			Theme:       "旅の記録",
			Description: "三日間の旅",
			TemplateSettings: map[string]any{
				"cover":     albumPage(1),
				"pages":     []any{albumPage(1)},
				"backCover": albumPage(1, "おわり"),
			},
			Photos: portfolioPhotos(map[string]any{}, map[string]any{}, map[string]any{}),
		}

		album := buildAlbumLayout(p)
		if album.BackCover == nil {
			t.Fatal("backCover = nil, want back cover")
		}
		backCover := album.BackCover.Frame
		if len(backCover.Slots) != 1 || backCover.Slots[0].Photo.PhotoNo != 3 {
			t.Errorf("back cover slots = %+v, want photos [3]", backCover.Slots)
		}
		// 裏表紙のメッセージ枠は、テーマ・説明文ではなく保存した文面を表示する
		if len(backCover.Texts) != 1 || backCover.Texts[0].Text != "おわり" {
			t.Errorf("back cover texts = %+v, want [おわり]", backCover.Texts)
		}
	})

	t.Run("裏表紙が未設定・オブジェクトでない場合は、裏表紙を nil にする", func(t *testing.T) {
		for _, backCover := range []any{nil, "裏表紙"} {
			settings := map[string]any{"pages": []any{albumPage(1)}}
			if backCover != nil {
				settings["backCover"] = backCover
			}
			album := buildAlbumLayout(Portfolio{Template: TemplateAlbum, TemplateSettings: settings,
				Photos: portfolioPhotos(map[string]any{})})
			if album.BackCover != nil {
				t.Errorf("backCover = %+v, want nil", album.BackCover)
			}
		}
	})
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

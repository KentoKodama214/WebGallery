package domain

import (
	"reflect"
	"testing"
)

// located は撮影場所を持つポートフォリオの写真を作る。
//
// 引数:
//   - photoNo: 写真番号（表示順にも使う）
//   - latitude: 緯度
//   - longitude: 経度
//   - name: 撮影場所の表示名
//
// 戻り値:
//   - 撮影場所を持つポートフォリオの写真
func located(photoNo int64, latitude, longitude float64, name string) PortfolioPhoto {
	return PortfolioPhoto{
		Photo:        photo(photoNo),
		DisplayOrder: int(photoNo),
		Settings:     map[string]any{},
		Location:     &Location{Latitude: latitude, Longitude: longitude, Name: name},
	}
}

// TestBuildLayout_Map は、地図型のポートフォリオから、撮影場所を持つ写真ごとにピンが組み立てられ、
// 同じ緯度・経度の写真は1本のピンにまとめられ、ピンは地点の先頭の写真の表示順に並ぶことを検証する。
func TestBuildLayout_Map(t *testing.T) {
	p := Portfolio{
		Template:         TemplateMap,
		TemplateSettings: map[string]any{},
		Photos: []PortfolioPhoto{
			located(1, 35.0394, 135.7292, "金閣寺"),
			located(2, 34.6873, 135.5262, "大阪城"),
			located(3, 35.0394, 135.7292, "金閣寺（別名）"),
		},
	}

	layout, err := BuildLayout(p)
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	mapLayout, ok := layout.(MapLayout)
	if !ok {
		t.Fatalf("layout = %T, want MapLayout", layout)
	}
	want := []MapPin{
		{Latitude: 35.0394, Longitude: 135.7292, LocationName: "金閣寺", Photos: []Photo{photo(1), photo(3)}},
		{Latitude: 34.6873, Longitude: 135.5262, LocationName: "大阪城", Photos: []Photo{photo(2)}},
	}
	if !reflect.DeepEqual(mapLayout.Pins, want) {
		t.Errorf("pins = %+v, want %+v", mapLayout.Pins, want)
	}
}

// TestBuildLayout_MapExcludesUnmappable は、撮影場所を持たない写真（未登録・位置情報が非公開）と、
// 管理者により非公開にされた写真をピンに含めないことを検証する。
func TestBuildLayout_MapExcludesUnmappable(t *testing.T) {
	hidden := located(3, 34.6873, 135.5262, "大阪城")
	hidden.HiddenByAdmin = true
	hidden.Photo = Photo{PhotoNo: 3}
	p := Portfolio{
		Template: TemplateMap,
		Photos: []PortfolioPhoto{
			{Photo: photo(1), DisplayOrder: 1, Settings: map[string]any{}},
			located(2, 35.0394, 135.7292, "金閣寺"),
			hidden,
		},
	}

	layout, err := BuildLayout(p)
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	pins := layout.(MapLayout).Pins
	if len(pins) != 1 || len(pins[0].Photos) != 1 || pins[0].Photos[0].PhotoNo != 2 {
		t.Errorf("pins = %+v, want only photo 2", pins)
	}
}

// TestBuildLayout_MapNoPins は、地図に表示できる写真がない場合、空のピンの一覧（nil ではない）を返すことを検証する。
func TestBuildLayout_MapNoPins(t *testing.T) {
	p := Portfolio{
		Template: TemplateMap,
		Photos:   portfolioPhotos(map[string]any{}),
	}

	layout, err := BuildLayout(p)
	if err != nil {
		t.Fatalf("unexpected error: %v", err)
	}
	pins := layout.(MapLayout).Pins
	if pins == nil || len(pins) != 0 {
		t.Errorf("pins = %#v, want empty slice", pins)
	}
}

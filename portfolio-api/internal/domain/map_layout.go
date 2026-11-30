package domain

// MapLayout は地図型のレイアウト（写真に登録された撮影場所をもとに日本地図上にピンを立て、ピンを選ぶと写真を見せる）。
type MapLayout struct {
	// Pins は地図に立てるピン（撮影地点ごとに1本。地点の先頭の写真の表示順に並べる）。
	Pins []MapPin
}

// MapPin は地図型のピン（同じ撮影地点の写真をまとめたもの）。
type MapPin struct {
	// Latitude はピンを立てる緯度。
	Latitude float64
	// Longitude はピンを立てる経度。
	Longitude float64
	// LocationName は撮影場所の表示名（同じ地点で表示名が異なる場合は、表示順で先頭の写真のもの）。
	LocationName string
	// Photos はピンを選んだときに見せる写真（表示順）。
	Photos []Photo
}

// isLayout は MapLayout を Layout として扱えるようにするためのマーカー。
func (MapLayout) isLayout() {}

// mapPoint は撮影地点（緯度・経度の組）。同じ地点の写真を1本のピンにまとめるためのキーに使う。
type mapPoint struct {
	latitude  float64
	longitude float64
}

// buildMapLayout は地図型のレイアウトを組み立てる。
//
// 撮影場所を持つ写真だけを地図に表示する（撮影場所が未登録・位置情報が非公開の写真は Location が nil のため表示しない）。
// 管理者により非公開にされた写真も表示しない。同じ緯度・経度の写真は1本のピンにまとめ、ピンは地点の先頭の写真の表示順に並べる。
//
// 引数:
//   - p: 地図型のポートフォリオ（Photos は表示順に並べたもの）
//
// 戻り値:
//   - 撮影地点ごとのピンを並べたレイアウト（表示できる写真がない場合はピンなし）
func buildMapLayout(p Portfolio) MapLayout {
	pins := make([]MapPin, 0)
	indexByPoint := make(map[mapPoint]int)
	for _, photo := range p.Photos {
		if photo.HiddenByAdmin || photo.Location == nil {
			continue
		}
		point := mapPoint{latitude: photo.Location.Latitude, longitude: photo.Location.Longitude}
		if index, ok := indexByPoint[point]; ok {
			pins[index].Photos = append(pins[index].Photos, photo.Photo)
			continue
		}
		indexByPoint[point] = len(pins)
		pins = append(pins, MapPin{
			Latitude:     point.latitude,
			Longitude:    point.longitude,
			LocationName: photo.Location.Name,
			Photos:       []Photo{photo.Photo},
		})
	}
	return MapLayout{Pins: pins}
}

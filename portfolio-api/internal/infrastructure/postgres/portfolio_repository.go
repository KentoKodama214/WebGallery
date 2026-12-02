// Package postgres は PostgreSQL からポートフォリオを読み取るリポジトリの実装。
//
// テーブル定義（DDL）は db/ 配下で管理し、書き込みは Java のバックエンドだけが行う。
// このパッケージは読み取り専用のロール（portfolio_reader）で接続する前提で、SELECT のみを発行する。
package postgres

import (
	"context"
	"errors"
	"strings"
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/KentoKodama214/WebGallery/portfolio-api/internal/domain"
)

// jst は撮影日時を返すタイムゾーン（日本時間）。撮影日時は撮影した場所の時刻として表示するため、
// Java のバックエンド（Consts.JST）と同じく日本時間に揃えて返す。
var jst = time.FixedZone("JST", 9*60*60)

// PortfolioRepository は usecase.PortfolioRepository の PostgreSQL 実装。
type PortfolioRepository struct {
	// pool は読み取り専用ロール（portfolio_reader）で接続したコネクションプール。
	pool *pgxpool.Pool
}

// NewPortfolioRepository は PortfolioRepository を生成する。
//
// 引数:
//   - pool: 読み取り専用ロール（portfolio_reader）で接続したコネクションプール
//
// 戻り値:
//   - 生成した PortfolioRepository
func NewPortfolioRepository(pool *pgxpool.Pool) *PortfolioRepository {
	return &PortfolioRepository{pool: pool}
}

// FindAccountNo はアカウントIDからアカウント番号を取得する。
//
// 引数:
//   - ctx: キャンセル・タイムアウトを伝えるコンテキスト
//   - accountID: 検索するアカウントID
//
// 戻り値:
//   - アカウント番号（存在しない場合は 0）
//   - アカウントが存在する場合は true、存在しない場合は false
//   - DB への問い合わせに失敗した場合はエラー（存在しない場合はエラーにしない）
func (r *PortfolioRepository) FindAccountNo(ctx context.Context, accountID string) (int64, bool, error) {
	var accountNo int64
	err := r.pool.QueryRow(ctx,
		`SELECT account_no FROM common.account WHERE account_id = $1`, accountID,
	).Scan(&accountNo)
	if errors.Is(err, pgx.ErrNoRows) {
		return 0, false, nil
	}
	if err != nil {
		return 0, false, err
	}
	return accountNo, true, nil
}

// ListPublished はアカウントの公開中のポートフォリオ一覧を、表示順に offset 件目から最大 limit 件取得する。
//
// keyword が空でない場合は、テーマ・タグ名（日本語・英語）のいずれかに部分一致（大文字・小文字を区別しない）
// するものに絞り込む。写真の枚数・先頭の写真は、削除済み・管理者により非公開にされた写真を除いて数える。タグはポートフォリオごとに問い合わせず
// 一括で取得する（一覧の件数に比例してクエリが増える N+1 を避ける）。
//
// 引数:
//   - ctx: キャンセル・タイムアウトを伝えるコンテキスト
//   - accountNo: ポートフォリオを所有するアカウントのアカウント番号
//   - keyword: 絞り込みの検索語（空文字の場合は絞り込まない）
//   - limit: 取得する最大件数
//   - offset: 取得開始位置（先頭から読み飛ばす件数）
//
// 戻り値:
//   - 表示順（同順の場合はポートフォリオ番号順）に並べたポートフォリオ（該当がない場合は空のスライス）
//   - DB への問い合わせに失敗した場合はエラー
func (r *PortfolioRepository) ListPublished(ctx context.Context, accountNo int64, keyword string, limit, offset int) ([]domain.PortfolioSummary, error) {
	// 検索語がない場合は NULL を渡し、絞り込み条件全体を無効にする
	var pattern *string
	if keyword != "" {
		p := toContainsPattern(keyword)
		pattern = &p
	}
	rows, err := r.pool.Query(ctx, `
		SELECT
			pm.portfolio_no,
			pm.theme,
			pm.description,
			pm.template_kbn::text,
			pm.updated_at,
			(
				SELECT COUNT(*)
				FROM photo.portfolio_photo pp
				INNER JOIN photo.photo_mst ph
					ON ph.account_no = pp.account_no AND ph.photo_no = pp.photo_no AND ph.is_deleted = false AND ph.is_hidden_by_admin = false
				WHERE pp.account_no = pm.account_no AND pp.portfolio_no = pm.portfolio_no
			) AS photo_count,
			cover.photo_no,
			cover.image_file_path,
			cover.photo_japanese_title,
			cover.photo_english_title,
			cover.direction_kbn::text,
			cover.photo_at,
			cover.caption
		FROM photo.portfolio_mst pm
		LEFT JOIN LATERAL (
			SELECT ph.photo_no, ph.image_file_path, ph.photo_japanese_title, ph.photo_english_title, ph.direction_kbn, ph.photo_at, ph.caption
			FROM photo.portfolio_photo pp
			INNER JOIN photo.photo_mst ph
				ON ph.account_no = pp.account_no AND ph.photo_no = pp.photo_no AND ph.is_deleted = false AND ph.is_hidden_by_admin = false
			WHERE pp.account_no = pm.account_no AND pp.portfolio_no = pm.portfolio_no
			ORDER BY pp.display_order
			LIMIT 1
		) cover ON true
		WHERE pm.account_no = $1
			AND pm.status_kbn = 'published'
			AND (
				$2::text IS NULL
				OR pm.theme ILIKE $2 ESCAPE '\'
				OR EXISTS (
					SELECT 1
					FROM photo.portfolio_tag_mst pt
					WHERE pt.account_no = pm.account_no
						AND pt.portfolio_no = pm.portfolio_no
						AND (pt.tag_japanese_name ILIKE $2 ESCAPE '\' OR pt.tag_english_name ILIKE $2 ESCAPE '\')
				)
			)
		ORDER BY pm.display_order, pm.portfolio_no
		LIMIT $3 OFFSET $4`, accountNo, pattern, limit, offset)
	if err != nil {
		return nil, err
	}
	summaries, err := pgx.CollectRows(rows, func(row pgx.CollectableRow) (domain.PortfolioSummary, error) {
		var (
			s          domain.PortfolioSummary
			template   string
			photoCount int64
			coverNo    *int64
			coverPath  *string
			coverJa    *string
			coverEn    *string
			coverDir   *string
			coverAt    *time.Time
			coverCap   *string
		)
		if err := row.Scan(&s.PortfolioNo, &s.Theme, &s.Description, &template, &s.UpdatedAt,
			&photoCount, &coverNo, &coverPath, &coverJa, &coverEn, &coverDir, &coverAt, &coverCap); err != nil {
			return s, err
		}
		s.Template = domain.TemplateKbn(template)
		s.PhotoCount = int(photoCount)
		if coverNo != nil {
			s.CoverPhoto = &domain.Photo{
				PhotoNo:       *coverNo,
				ImageFilePath: *coverPath,
				JapaneseTitle: *coverJa,
				EnglishTitle:  *coverEn,
				Direction:     domain.Direction(*coverDir),
				PhotoAt:       coverAt.In(jst),
				Caption:       *coverCap,
			}
		}
		return s, nil
	})
	if err != nil {
		return nil, err
	}

	portfolioNos := make([]int64, 0, len(summaries))
	for _, s := range summaries {
		portfolioNos = append(portfolioNos, s.PortfolioNo)
	}
	tags, err := r.findTags(ctx, accountNo, portfolioNos)
	if err != nil {
		return nil, err
	}
	for i := range summaries {
		summaries[i].Tags = tagsOrEmpty(tags[summaries[i].PortfolioNo])
	}
	return summaries, nil
}

// FindPublished は公開中のポートフォリオを、表示順の写真（削除済みの写真を除く）・タグとあわせて取得する。
//
// 引数:
//   - ctx: キャンセル・タイムアウトを伝えるコンテキスト
//   - accountNo: ポートフォリオを所有するアカウントのアカウント番号
//   - portfolioNo: 取得するポートフォリオのポートフォリオ番号
//
// 戻り値:
//   - 公開中のポートフォリオ。存在しない・公開されていない・他アカウントのものの場合は nil
//   - DB への問い合わせに失敗した場合はエラー
func (r *PortfolioRepository) FindPublished(ctx context.Context, accountNo, portfolioNo int64) (*domain.Portfolio, error) {
	var (
		p        domain.Portfolio
		template string
		settings map[string]any
	)
	err := r.pool.QueryRow(ctx, `
		SELECT account_no, portfolio_no, theme, description, template_kbn::text, template_settings, updated_at
		FROM photo.portfolio_mst
		WHERE account_no = $1
			AND portfolio_no = $2
			AND status_kbn = 'published'`, accountNo, portfolioNo,
	).Scan(&p.AccountNo, &p.PortfolioNo, &p.Theme, &p.Description, &template, &settings, &p.UpdatedAt)
	if errors.Is(err, pgx.ErrNoRows) {
		return nil, nil
	}
	if err != nil {
		return nil, err
	}
	p.Template = domain.TemplateKbn(template)
	p.TemplateSettings = settingsOrEmpty(settings)

	photos, err := r.findPhotos(ctx, accountNo, portfolioNo)
	if err != nil {
		return nil, err
	}
	p.Photos = photos

	tags, err := r.findTags(ctx, accountNo, []int64{portfolioNo})
	if err != nil {
		return nil, err
	}
	p.Tags = tagsOrEmpty(tags[portfolioNo])
	return &p, nil
}

// findPhotos はポートフォリオに設定した写真を、写真単位のテンプレート設定とあわせて取得する。
//
// 引数:
//   - ctx: キャンセル・タイムアウトを伝えるコンテキスト
//   - accountNo: ポートフォリオを所有するアカウントのアカウント番号
//   - portfolioNo: 写真を取得するポートフォリオのポートフォリオ番号
//
// 戻り値:
//   - 表示順に並べた写真（削除済みの写真は含めない。管理者により非公開にされた写真は、グリッド型で枠を保つため
//     HiddenByAdmin を立て、写真番号以外を持たない状態で含める。撮影場所は、位置情報を公開している、公開中の地図型の
//     ポートフォリオに設定された写真だけが持つ。写真がない場合は空のスライス）
//   - DB への問い合わせに失敗した場合はエラー
func (r *PortfolioRepository) findPhotos(ctx context.Context, accountNo, portfolioNo int64) ([]domain.PortfolioPhoto, error) {
	rows, err := r.pool.Query(ctx, `
		SELECT
			pp.display_order,
			pp.photo_settings,
			ph.photo_no,
			ph.image_file_path,
			ph.photo_japanese_title,
			ph.photo_english_title,
			ph.direction_kbn::text,
			ph.is_hidden_by_admin,
			ph.photo_at,
			ph.caption,
			loc.latitude::float8,
			loc.longitude::float8,
			loc.display_name
		FROM photo.portfolio_photo pp
		INNER JOIN photo.photo_mst ph
			ON ph.account_no = pp.account_no AND ph.photo_no = pp.photo_no AND ph.is_deleted = false
		-- 撮影場所は、位置情報を公開している、公開中の地図型のポートフォリオに設定された写真のものだけを読める（ビューで絞り込み済み）
		LEFT JOIN photo.portfolio_photo_location loc
			ON loc.account_no = ph.account_no AND loc.photo_no = ph.photo_no
		WHERE pp.account_no = $1 AND pp.portfolio_no = $2
		ORDER BY pp.display_order`, accountNo, portfolioNo)
	if err != nil {
		return nil, err
	}
	return pgx.CollectRows(rows, func(row pgx.CollectableRow) (domain.PortfolioPhoto, error) {
		var (
			pp           domain.PortfolioPhoto
			settings     map[string]any
			direction    string
			latitude     *float64
			longitude    *float64
			locationName *string
		)
		if err := row.Scan(&pp.DisplayOrder, &settings, &pp.Photo.PhotoNo, &pp.Photo.ImageFilePath,
			&pp.Photo.JapaneseTitle, &pp.Photo.EnglishTitle, &direction, &pp.HiddenByAdmin,
			&pp.Photo.PhotoAt, &pp.Photo.Caption, &latitude, &longitude, &locationName); err != nil {
			return pp, err
		}
		pp.Settings = settingsOrEmpty(settings)
		if pp.HiddenByAdmin {
			// 公開ページに出さない写真のため、オブジェクトキー・タイトル等は後続の処理へ渡さない
			pp.Photo = domain.Photo{PhotoNo: pp.Photo.PhotoNo}
			return pp, nil
		}
		pp.Photo.Direction = domain.Direction(direction)
		pp.Photo.PhotoAt = pp.Photo.PhotoAt.In(jst)
		if latitude != nil && longitude != nil && locationName != nil {
			pp.Location = &domain.Location{Latitude: *latitude, Longitude: *longitude, Name: *locationName}
		}
		return pp, nil
	})
}

// findTags は複数のポートフォリオのタグを一括で取得し、ポートフォリオ番号ごとにタグ番号順でまとめる。
//
// 引数:
//   - ctx: キャンセル・タイムアウトを伝えるコンテキスト
//   - accountNo: ポートフォリオを所有するアカウントのアカウント番号
//   - portfolioNos: タグを取得するポートフォリオのポートフォリオ番号（空の場合は DB へ問い合わせない）
//
// 戻り値:
//   - ポートフォリオ番号をキー、タグ番号順のタグを値とするマップ（タグがないポートフォリオはキーを持たない）
//   - DB への問い合わせに失敗した場合はエラー
func (r *PortfolioRepository) findTags(ctx context.Context, accountNo int64, portfolioNos []int64) (map[int64][]domain.Tag, error) {
	result := make(map[int64][]domain.Tag)
	if len(portfolioNos) == 0 {
		return result, nil
	}
	rows, err := r.pool.Query(ctx, `
		SELECT portfolio_no, tag_japanese_name, tag_english_name
		FROM photo.portfolio_tag_mst
		WHERE account_no = $1 AND portfolio_no = ANY($2)
		ORDER BY portfolio_no, tag_no`, accountNo, portfolioNos)
	if err != nil {
		return nil, err
	}
	// ポートフォリオ番号とタグの組（行の順＝ポートフォリオ番号・タグ番号順）
	type portfolioTag struct {
		portfolioNo int64
		tag         domain.Tag
	}
	portfolioTags, err := pgx.CollectRows(rows, func(row pgx.CollectableRow) (portfolioTag, error) {
		var pt portfolioTag
		err := row.Scan(&pt.portfolioNo, &pt.tag.JapaneseName, &pt.tag.EnglishName)
		return pt, err
	})
	if err != nil {
		return nil, err
	}
	for _, pt := range portfolioTags {
		result[pt.portfolioNo] = append(result[pt.portfolioNo], pt.tag)
	}
	return result, nil
}

// toContainsPattern は検索語を部分一致の LIKE パターンに変換する。
//
// 検索語に含まれる LIKE のワイルドカード文字（% と _）とエスケープ文字（\）は、文字そのものとして一致させるためエスケープする
// （Java 側の PortfolioMstRepositoryImpl#toContainsPattern と同じ規則）。
//
// 引数:
//   - keyword: 絞り込みの検索語（空文字でないもの）
//
// 戻り値:
//   - エスケープした検索語の前後に % を付けた LIKE パターン（ESCAPE '\' と組み合わせて使う）
func toContainsPattern(keyword string) string {
	escaped := strings.NewReplacer(`\`, `\\`, `%`, `\%`, `_`, `\_`).Replace(keyword)
	return "%" + escaped + "%"
}

// tagsOrEmpty はタグがない場合（nil）に空のスライスへ置き換える（呼び出し側で nil と空を区別しなくてよいようにする）。
//
// 引数:
//   - tags: ポートフォリオのタグ（タグがない場合は nil）
//
// 戻り値:
//   - tags が nil の場合は空のスライス、それ以外は tags をそのまま返す
func tagsOrEmpty(tags []domain.Tag) []domain.Tag {
	if tags == nil {
		return []domain.Tag{}
	}
	return tags
}

// settingsOrEmpty はテンプレート設定が nil（JSON の null）の場合に空のマップへ置き換える。
//
// 引数:
//   - settings: DB から読み取ったテンプレート設定
//
// 戻り値:
//   - settings が nil の場合は空のマップ、それ以外は settings をそのまま返す
func settingsOrEmpty(settings map[string]any) map[string]any {
	if settings == nil {
		return map[string]any{}
	}
	return settings
}

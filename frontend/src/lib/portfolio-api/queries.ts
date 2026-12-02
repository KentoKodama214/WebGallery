/**
 * portfolio-api に送る GraphQL クエリ
 *
 * スキーマの正本は `portfolio-api/graph/schema.graphqls`。フィールドを追加・変更した場合は、
 * `types.ts` の型も合わせて更新すること。
 */

const PHOTO_FIELDS = "photoNo url japaneseTitle englishTitle direction";

/** 公開中のポートフォリオ一覧（keyword でテーマ・タグ名を部分一致で絞り込み、表示順で先頭から最大 limit 件） */
export const PUBLISHED_PORTFOLIOS_QUERY = `query PublishedPortfolios($accountId: ID!, $keyword: String, $limit: Int) {
  publishedPortfolios(accountId: $accountId, keyword: $keyword, limit: $limit) {
    portfolios {
      portfolioNo theme description template photoCount updatedAt
      tags { japaneseName englishName }
      coverPhoto { ${PHOTO_FIELDS} }
    }
    hasNext
  }
}`;

/** 公開中のポートフォリオ（テンプレートごとのレイアウトを含む） */
export const PUBLISHED_PORTFOLIO_QUERY = `query PublishedPortfolio($accountId: ID!, $portfolioNo: Int!) {
  publishedPortfolio(accountId: $accountId, portfolioNo: $portfolioNo) {
    portfolioNo theme description template updatedAt
    tags { japaneseName englishName }
    layout {
      __typename
      ... on FeatureLayout { sections { theme subTheme description photo { ${PHOTO_FIELDS} } } }
      ... on GridLayout { rows { pattern photos { photo { ${PHOTO_FIELDS} } } } }
      ... on FrameLayout {
        width height backgroundColor borderColor borderWidth shadow
        slots { x y width height rotation borderColor borderWidth shadow photo { ${PHOTO_FIELDS} } }
        texts { x y width rotation fontFamily fontSize color align bold italic text }
      }
      ... on AlbumLayout {
        pageWidth pageHeight
        cover {
          frame {
            width height backgroundColor borderColor borderWidth shadow
            slots { x y width height rotation borderColor borderWidth shadow photo { ${PHOTO_FIELDS} } }
            texts { x y width rotation fontFamily fontSize color align bold italic text }
          }
        }
        pages {
          frame {
            width height backgroundColor borderColor borderWidth shadow
            slots { x y width height rotation borderColor borderWidth shadow photo { ${PHOTO_FIELDS} } }
            texts { x y width rotation fontFamily fontSize color align bold italic text }
          }
        }
        backCover {
          frame {
            width height backgroundColor borderColor borderWidth shadow
            slots { x y width height rotation borderColor borderWidth shadow photo { ${PHOTO_FIELDS} } }
            texts { x y width rotation fontFamily fontSize color align bold italic text }
          }
        }
      }
      ... on MapLayout { pins { latitude longitude locationName photos { ${PHOTO_FIELDS} photoAt caption } } }
    }
  }
}`;

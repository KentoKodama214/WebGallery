package com.web.gallery.presentation.request.photo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 公開ページでのポートフォリオ閲覧記録時のリクエストボディを保持するクラス */
@Schema(description = "ポートフォリオ閲覧記録リクエスト")
@Data
public class PortfolioViewRequest {

  /**
   * クライアント（ブラウザ）が取得した遷移元URL（{@code document.referrer}）
   *
   * <p>サーバーが受け取るHTTPリクエストのRefererヘッダーは、公開ページからのAPI呼び出しである以上常に自ページの
   * URLになってしまい、外部サイトからの本来の流入元を表さない。そのためフロントエンドが{@code document.referrer}を このプロパティとして明示的に送信する
   */
  @Schema(description = "クライアントが取得した遷移元URL（document.referrer）", example = "https://example.com/")
  @Size(max = 2048, message = "{validation.common.max_length}")
  private String referer;
}

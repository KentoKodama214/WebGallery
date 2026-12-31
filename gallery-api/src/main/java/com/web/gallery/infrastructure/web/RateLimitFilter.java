package com.web.gallery.infrastructure.web;

import com.web.gallery.domain.constant.ApiRoutes;
import com.web.gallery.domain.constant.MessageConst;
import com.web.gallery.domain.model.common.IpAddress;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 送信元ネットワークごとにエンドポイントのカテゴリ別リクエスト数を数え、上限を超えたリクエストを 429 で拒否するフィルター
 *
 * <p>送信元ネットワークは、IPv4ではアドレスそのもの、IPv6では/64のプレフィックス（{@link IpAddress#toNetwork()}）。
 * IPv6では1契約・1台に/64が割り当てられるのが一般的で、アドレス単位で数えると範囲内でアドレスを変えるだけで制限をすり抜けられるため
 *
 * <p>前段（WAF / ロードバランサ）のレート制限に加えたアプリ側の多層防御。とくにログインの総当たり・
 * アカウント登録スパムに対して低いしきい値を適用する。認証・認可より前に実行し、無駄な認証処理を避ける。
 * IP単位のため共有NAT（CGNAT・社内NAT）配下では誤検知しうる。厳密な制御は前段のWAFに委ね、 アカウント単位のロック（ログイン失敗3回）と併せた多層防御と位置づける。
 *
 * <p>送信元IPは {@code HttpServletRequest#getRemoteAddr()} で取得する。これは {@link ForwardedForFilter} が
 * `X-Forwarded-For` を解決した後の値であり、信頼できるプロキシ（`app.forwarded.trusted-proxies` / 環境変数
 * `TRUSTED_PROXIES`）経由のリクエストでのみ実クライアントIPになる。フロントの `/api` プロキシは 実クライアントIPを `X-Forwarded-For` に載せ直す。
 *
 * @author Kento Kodama
 * @version 1.0.0
 * @since 1.0.0
 */
@Slf4j
@Component
public class RateLimitFilter extends OncePerRequestFilter {

  /** 429 レスポンスのエラーコード */
  private static final String ERROR_CODE = "E-A-0003";

  /** 429 レスポンスの Retry-After ヘッダー値（秒） */
  private static final String RETRY_AFTER_SECONDS = "60";

  private final RateLimitConfig rateLimitConfig;

  private final RateLimiter rateLimiter;

  private final ClientIpResolver clientIpResolver;

  /**
   * コンストラクタ
   *
   * @param rateLimitConfig レート制限の設定
   * @param rateLimiter レート制限のカウンタ
   * @param clientIpResolver 送信元IPアドレス取得のHelper
   */
  public RateLimitFilter(
      RateLimitConfig rateLimitConfig, RateLimiter rateLimiter, ClientIpResolver clientIpResolver) {
    this.rateLimitConfig = rateLimitConfig;
    this.rateLimiter = rateLimiter;
    this.clientIpResolver = clientIpResolver;
  }

  /** ポートフォリオ閲覧記録エンドポイントのパスパターン */
  private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

  /** エンドポイントのカテゴリ */
  private enum Category {
    AUTH,
    REGISTER,
    VIEW_LOG,
    GENERAL
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !rateLimitConfig.isEnabled()
        || !request.getRequestURI().startsWith(ApiRoutes.API_PREFIX);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {

    Category category = resolveCategory(request);
    RateLimitConfig.Bucket bucket = bucketOf(category);
    IpAddress clientIpAddress = clientIpResolver.resolve(request);
    String clientIp = clientIpAddress.value();
    String key = clientIpAddress.toNetwork().value() + "|" + category.name();

    if (!rateLimiter.tryAcquire(key, new RateLimiter.Rule(bucket.capacity(), bucket.window()))) {
      log.info("Rate limit exceeded. (category: {}, clientIp: {})", category, clientIp);
      writeTooManyRequests(response);
      return;
    }

    filterChain.doFilter(request, response);
  }

  /**
   * リクエストのパス・メソッドからカテゴリを判定する
   *
   * @param request リクエスト
   * @return カテゴリ
   */
  private Category resolveCategory(HttpServletRequest request) {
    String uri = request.getRequestURI();
    // ログイン・復旧のみ厳格な枠にする。トークンリフレッシュは128bitのランダムトークンで
    // 総当たり不能なため GENERAL 枠で足りる（正常系では15分ごとに1回程度）
    // パスキーの認証オプション・復旧オプションの発行は未ログインでDBへチャレンジを書き込むため、ログインと同じ枠で絞る
    // （パスキーログイン・復旧とそれらのオプション発行は同じ枠を共有する）
    if (uri.equals(ApiRoutes.API_AUTH_PASSKEY_OPTIONS)
        || uri.equals(ApiRoutes.API_AUTH_PASSKEY_LOGIN)
        || uri.equals(ApiRoutes.API_AUTH_RECOVERY_OPTIONS)
        || uri.equals(ApiRoutes.API_AUTH_RECOVERY_LOGIN)) {
      return Category.AUTH;
    }
    // 新規登録オプションの発行は未ログインでDBへチャレンジを書き込むため、アカウント登録と同じ枠で絞る
    if ("POST".equalsIgnoreCase(request.getMethod())
        && uri.equals(ApiRoutes.API_ACCOUNT_SIGNUP_OPTIONS)) {
      return Category.REGISTER;
    }
    if ("POST".equalsIgnoreCase(request.getMethod()) && uri.equals(ApiRoutes.API_ACCOUNTS)) {
      return Category.REGISTER;
    }
    // ポートフォリオ閲覧記録は未ログインで閲覧ログを書き込めるため、専用の枠で絞る
    if ("POST".equalsIgnoreCase(request.getMethod())
        && PATH_MATCHER.match(ApiRoutes.API_PORTFOLIO_VIEWS, uri)) {
      return Category.VIEW_LOG;
    }
    return Category.GENERAL;
  }

  /**
   * カテゴリに対応するしきい値を返す
   *
   * @param category カテゴリ
   * @return しきい値
   */
  private RateLimitConfig.Bucket bucketOf(Category category) {
    return switch (category) {
      case AUTH -> rateLimitConfig.getAuth();
      case REGISTER -> rateLimitConfig.getRegister();
      case VIEW_LOG -> rateLimitConfig.getViewLog();
      case GENERAL -> rateLimitConfig.getGeneral();
    };
  }

  /**
   * 429 Too Many Requests のJSONレスポンスを書き込む
   *
   * @param response レスポンス
   * @throws IOException 書き込みに失敗した場合
   */
  private void writeTooManyRequests(HttpServletResponse response) throws IOException {
    String body =
        String.format(
            "{\"httpStatus\":%d,\"errorCode\":\"%s\",\"errorMessage\":\"%s\"}",
            HttpStatus.TOO_MANY_REQUESTS.value(), ERROR_CODE, MessageConst.ERR_TOO_MANY_REQUESTS);
    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);

    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setHeader(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS);
    response.setContentLength(bytes.length);
    response.getOutputStream().write(bytes);
  }
}

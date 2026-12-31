package com.web.gallery.application.service.impl.photo;

import com.web.gallery.application.config.AccessLogConfig;
import com.web.gallery.application.helper.GeoIpResolver;
import com.web.gallery.application.model.account.AccountModel;
import com.web.gallery.application.model.photo.PortfolioViewLogModel;
import com.web.gallery.application.model.photo.PortfolioViewModel;
import com.web.gallery.application.repository.account.AccountRepository;
import com.web.gallery.application.repository.photo.PortfolioViewLogRepository;
import com.web.gallery.application.service.photo.PortfolioViewService;
import com.web.gallery.domain.model.common.AccessLogDedupWindowMinutes;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 公開ページでのポートフォリオの閲覧に関するビジネスロジックを扱うServiceの実装クラス */
@Service
@RequiredArgsConstructor
public class PortfolioViewServiceImpl implements PortfolioViewService {

  private final AccountRepository accountRepository;
  private final PortfolioViewLogRepository portfolioViewLogRepository;
  private final GeoIpResolver geoIpResolver;
  private final AccessLogConfig accessLogConfig;

  /**
   * 公開ページでのポートフォリオの閲覧を記録する
   *
   * <p>公開中かどうかの確認は、登録と同じSQLで行う（{@link PortfolioViewLogRepository#saveIfPublished}）。
   * 閲覧者がポートフォリオの所有者本人の場合は、写真詳細閲覧ログと同じく記録しない（自分自身のポートフォリオを見ただけでは記録しない）。
   * 同じポートフォリオ・送信元ネットワーク・閲覧者の記録は、重複排除の時間幅（{@code app.access-log.dedup-window-minutes}）内なら1回だけ残す
   *
   * @param portfolioViewModel {@link PortfolioViewModel}
   */
  @Override
  @Transactional
  public void recordView(PortfolioViewModel portfolioViewModel) {
    AccountModel ownerAccount =
        accountRepository.getByAccountId(portfolioViewModel.getPortfolioAccountId());
    if (Objects.isNull(ownerAccount)) {
      return;
    }

    boolean isOwnPortfolio =
        portfolioViewModel.getAccountNo() != null
            && portfolioViewModel.getAccountNo().equals(ownerAccount.getAccountNo());
    if (isOwnPortfolio) {
      return;
    }

    portfolioViewLogRepository.saveIfPublished(
        PortfolioViewLogModel.builder()
            .portfolioAccountNo(ownerAccount.getAccountNo())
            .portfolioNo(portfolioViewModel.getPortfolioNo())
            .accountNo(portfolioViewModel.getAccountNo())
            // 遷移元はオリジンだけを残す（パス・クエリ文字列は閲覧者に関わる情報を含みうるため）
            .referer(portfolioViewModel.getReferer().toOrigin())
            .ipAddress(portfolioViewModel.getIpAddress())
            .geoLocation(geoIpResolver.resolve(portfolioViewModel.getIpAddress()))
            .build(),
        new AccessLogDedupWindowMinutes(accessLogConfig.getDedupWindowMinutes()));
  }
}

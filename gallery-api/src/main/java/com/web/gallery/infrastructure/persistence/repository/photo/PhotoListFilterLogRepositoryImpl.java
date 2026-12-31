package com.web.gallery.infrastructure.persistence.repository.photo;

import com.web.gallery.application.model.photo.PhotoListFilterLogModel;
import com.web.gallery.application.repository.photo.PhotoListFilterLogRepository;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.common.AccessLogDedupWindowMinutes;
import com.web.gallery.domain.model.common.AccessLogMaxRecordsPerWindow;
import com.web.gallery.domain.model.common.AccessLogRetentionDays;
import com.web.gallery.infrastructure.persistence.entity.photo.PhotoListFilterLog;
import com.web.gallery.infrastructure.persistence.entity.photo.PhotoListFilterLogCondition;
import com.web.gallery.infrastructure.persistence.mapper.photo.PhotoListFilterLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 写真一覧絞り込みログデータを永続化するRepositoryの実装クラス
 *
 * @author Kento Kodama
 * @version 1.0.0
 * @since 1.0.0
 */
@Repository
@RequiredArgsConstructor
public class PhotoListFilterLogRepositoryImpl implements PhotoListFilterLogRepository {
  private final PhotoListFilterLogMapper photoListFilterLogMapper;

  /**
   * {@inheritDoc}
   *
   * <p>呼び出し元（写真一覧取得）は{@code readOnly = true}のトランザクションで実行されるため、
   * REQUIRES_NEWで独立した書き込みトランザクションとして保存する。 重複排除の判定とINSERTの間に同じ記録が割り込まないよう、アドバイザリロックで直列化してから登録する
   */
  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void save(
      PhotoListFilterLogModel photoListFilterLogModel,
      AccessLogDedupWindowMinutes dedupWindowMinutes,
      AccessLogMaxRecordsPerWindow maxRecordsPerWindow) {
    PhotoListFilterLog photoListFilterLog = PhotoListFilterLog.from(photoListFilterLogModel);
    // 絞り込み条件はロックキーに含めない（同じギャラリー・送信元ネットワーク・閲覧者の記録を直列化すれば足りる）
    photoListFilterLogMapper.lockForDedup(
        "photo_list_filter_log:"
            + photoListFilterLog.getPhotoAccountNo()
            + ":"
            + photoListFilterLog.getIpNetwork()
            + ":"
            + photoListFilterLog.getAccountNo());
    photoListFilterLogMapper.insert(
        photoListFilterLog, dedupWindowMinutes.value(), maxRecordsPerWindow.value());
  }

  @Override
  public Integer deleteExpired(AccessLogRetentionDays retentionDays) {
    return photoListFilterLogMapper.deleteExpired(retentionDays.value());
  }

  @Override
  public void deleteByPhotoAccountNo(AccountNo photoAccountNo) {
    photoListFilterLogMapper.delete(
        PhotoListFilterLogCondition.byPhotoAccountNo(photoAccountNo.value()));
  }
}

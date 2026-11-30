"use client";

import { AlbumBook } from "@/components/album/AlbumBook";
import { AlbumPageFrame } from "@/components/album/AlbumPageFrame";
import { getPagePhotoOffsets, type AlbumSettingsValue } from "@/lib/album/settings";
import { FramePreview } from "./FramePreview";
import type { SelectedPhoto } from "./types";

interface AlbumPreviewProps {
  /** 編集中のアルバムの設定 */
  album: AlbumSettingsValue;
  /** 表示順の写真（先頭のページの写真枠から順に当てはめる） */
  photos: SelectedPhoto[];
}

/**
 * アルバム型のプレビュー
 *
 * 公開ページと同じく見開きで並べ、ドラッグ・←→キー・＜＞ボタンでページを捲れる。
 * 写真の当てはめ方・空き枠の表示は額縁型のプレビュー（{@link FramePreview}）と同じ。
 */
export function AlbumPreview({ album, photos }: AlbumPreviewProps) {
  const offsets = getPagePhotoOffsets(album.pages);
  return (
    <div data-testid="album-preview">
      <AlbumBook
        pageSize={album.pageSize}
        pageCount={album.pages.length}
        label="アルバムのプレビュー"
        renderPage={(index) => {
          const page = album.pages[index];
          return (
            <AlbumPageFrame pageSize={album.pageSize} frameSize={page.definition.size}>
              <FramePreview
                definition={page.definition}
                photos={photos}
                messages={page.messages}
                photoOffset={offsets[index]}
              />
            </AlbumPageFrame>
          );
        }}
      />
    </div>
  );
}

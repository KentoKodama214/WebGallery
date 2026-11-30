"use client";

import { AlbumBook } from "@/components/album/AlbumBook";
import { AlbumBackCover, AlbumCover } from "@/components/album/AlbumCover";
import { AlbumPageFrame } from "@/components/album/AlbumPageFrame";
import {
  countAlbumSlots,
  countCoverSlots,
  getCoverMessages,
  getPagePhotoOffsets,
  type AlbumSettingsValue,
} from "@/lib/album/settings";
import { FramePreview } from "./FramePreview";
import type { SelectedPhoto } from "./types";

interface AlbumPreviewProps {
  /** 編集中のアルバムの設定 */
  album: AlbumSettingsValue;
  /** 表示順の写真（先頭のページの写真枠から順に当てはめる） */
  photos: SelectedPhoto[];
  /** 入力中のテーマ（表紙の題名） */
  theme: string;
  /** 入力中の説明文（表紙に載せる） */
  description: string;
}

/**
 * アルバム型のプレビュー
 *
 * 公開ページと同じく、表紙・ページ・裏表紙を見開きで並べ、ドラッグ・←→キー・＜＞ボタンでページを捲れる。表紙は、額縁を適用した場合は
 * 額縁に表示順の先頭の写真と入力中のテーマ・説明文を、未適用の場合はテーマと説明文を載せた写真なしの既定の表紙を表示する。
 * 裏表紙は、額縁を適用した場合は額縁に最後のページの続きの写真と入力した文面を、未適用の場合は写真なしの既定の裏表紙を表示する。
 * 写真の当てはめ方・空き枠の表示は額縁型のプレビュー（{@link FramePreview}）と同じ。
 */
export function AlbumPreview({ album, photos, theme, description }: AlbumPreviewProps) {
  const { cover, backCover } = album;
  const offsets = getPagePhotoOffsets(album.pages, countCoverSlots(cover));
  // 裏表紙の写真は、最後のページの写真の続きから当てはめる
  const backCoverOffset = countAlbumSlots({ cover, pages: album.pages, backCover: null });
  return (
    <div data-testid="album-preview">
      <AlbumBook
        pageSize={album.pageSize}
        pageCount={album.pages.length}
        label="アルバムのプレビュー"
        cover={
          cover ? (
            <AlbumPageFrame pageSize={album.pageSize} frameSize={cover.definition.size}>
              <FramePreview
                definition={cover.definition}
                photos={photos}
                messages={getCoverMessages(cover, theme.trim(), description)}
              />
            </AlbumPageFrame>
          ) : (
            <AlbumCover theme={theme.trim()} description={description} />
          )
        }
        backCover={
          backCover ? (
            <AlbumPageFrame pageSize={album.pageSize} frameSize={backCover.definition.size}>
              <FramePreview
                definition={backCover.definition}
                photos={photos}
                messages={backCover.messages}
                photoOffset={backCoverOffset}
              />
            </AlbumPageFrame>
          ) : (
            <AlbumBackCover />
          )
        }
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

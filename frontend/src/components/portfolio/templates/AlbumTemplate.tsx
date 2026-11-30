"use client";

import type { AlbumLayout, AlbumPageFrame as AlbumPageFrameLayout } from "@/lib/portfolio-api/types";
import type { FrameFontFamily, FrameTextAlign } from "@/lib/frame/definition";
import { AlbumBook } from "@/components/album/AlbumBook";
import { AlbumPageFrame } from "@/components/album/AlbumPageFrame";
import { FrameCanvas } from "@/components/frame/FrameCanvas";

/**
 * ページの額縁に当てはめた写真のタイトルから、額縁の代替テキストを作る
 *
 * @param frame ページの額縁
 * @param pageNumber ページ番号（1始まり）
 * @returns 代替テキスト
 */
function toFrameLabel(frame: AlbumPageFrameLayout, pageNumber: number): string {
  const titles = frame.slots
    .map((slot) => slot.photo?.japaneseTitle || slot.photo?.englishTitle)
    .filter((title): title is string => !!title);
  return titles.length > 0 ? `${pageNumber}ページ目の写真：${titles.join("、")}` : `${pageNumber}ページ目`;
}

/**
 * アルバム型テンプレート
 *
 * 額縁テンプレートを1ページずつ当てはめたページを見開きで並べ、ドラッグ・←→キー・＜＞ボタンでページを捲って見せる。
 * 各ページの額縁は、ページの中に縦横比を保って収める。管理者により非公開にされた写真の枠（photo が null）は、
 * ページの構成を保つため空けたまま表示する。
 */
export function AlbumTemplate({ layout }: { layout: AlbumLayout }) {
  const pageSize = { width: layout.pageWidth, height: layout.pageHeight };
  return (
    <div className="w-full max-w-[1400px] mx-auto px-2 py-4" data-testid="album-template">
      <AlbumBook
        pageSize={pageSize}
        pageCount={layout.pages.length}
        label="フォトアルバム"
        renderPage={(index) => {
          const { frame } = layout.pages[index];
          return (
            <AlbumPageFrame pageSize={pageSize} frameSize={{ width: frame.width, height: frame.height }}>
              <FrameCanvas
                size={{ width: frame.width, height: frame.height }}
                backgroundColor={frame.backgroundColor}
                borderColor={frame.borderColor}
                borderWidth={frame.borderWidth}
                label={toFrameLabel(frame, index + 1)}
                slots={frame.slots.map((slot) => ({
                  ...slot,
                  photo: slot.photo
                    ? { url: slot.photo.url, alt: slot.photo.japaneseTitle || slot.photo.englishTitle }
                    : null,
                }))}
                texts={frame.texts.map((text) => ({
                  ...text,
                  fontFamily: text.fontFamily.toLowerCase() as FrameFontFamily,
                  align: text.align.toLowerCase() as FrameTextAlign,
                }))}
              />
            </AlbumPageFrame>
          );
        }}
      />
    </div>
  );
}

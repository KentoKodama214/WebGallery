"use client";

import type { AlbumLayout, AlbumPageFrame as AlbumPageFrameLayout } from "@/lib/portfolio-api/types";
import type { FrameFontFamily, FrameTextAlign } from "@/lib/frame/definition";
import { AlbumBook } from "@/components/album/AlbumBook";
import { AlbumBackCover, AlbumCover } from "@/components/album/AlbumCover";
import { AlbumPageFrame } from "@/components/album/AlbumPageFrame";
import { FrameCanvas } from "@/components/frame/FrameCanvas";

/**
 * ページ・表紙の額縁に当てはめた写真のタイトルから、額縁の代替テキストを作る
 *
 * @param frame ページ・表紙の額縁
 * @param name ページの名前（「1ページ目」「表紙」等）
 * @returns 代替テキスト
 */
function toFrameLabel(frame: AlbumPageFrameLayout, name: string): string {
  const titles = frame.slots
    .map((slot) => slot.photo?.japaneseTitle || slot.photo?.englishTitle)
    .filter((title): title is string => !!title);
  return titles.length > 0 ? `${name}の写真：${titles.join("、")}` : name;
}

/**
 * 公開ページのアルバムの縦幅の上限（画面の縦幅に対する比率）
 *
 * 公開ページはアルバム型の場合にテーマ・説明文・タグを表示せず（表紙に載せる）、上に戻るリンクだけを置くため、
 * 編集画面のプレビュー（既定の 70）より大きくする。1024×768・1280×900 で下の＜＞ボタンまで画面に収まる値にする。
 */
const PUBLIC_MAX_HEIGHT_VH = 80;

/**
 * アルバム型テンプレート
 *
 * 額縁テンプレートを1ページずつ当てはめたページを見開きで並べ、ドラッグ・←→キー・＜＞ボタンでページを捲って見せる。
 * 1ページ目の前に表紙を、最後のページの後に裏表紙を置く。表紙は、額縁を適用した場合はページと同じく額縁を
 * （1つ目・2つ目のメッセージ枠にテーマ・説明文が入る）、未適用の場合はテーマと説明文を載せた写真なしの既定の表紙を表示する。
 * 裏表紙は、額縁を適用した場合はページと同じく額縁を、未適用の場合は写真なしの既定の裏表紙を表示する。
 * 各ページの額縁は、ページの中に縦横比を保って収める。管理者により非公開にされた写真の枠（photo が null）は、
 * ページの構成を保つため空けたまま表示する。
 */
export function AlbumTemplate({
  layout,
  theme,
  description,
}: {
  layout: AlbumLayout;
  /** ポートフォリオのテーマ（表紙の題名） */
  theme: string;
  /** ポートフォリオの説明文（表紙に載せる） */
  description: string;
}) {
  const pageSize = { width: layout.pageWidth, height: layout.pageHeight };

  /**
   * ページ・表紙の額縁を、ページの中に縦横比を保って収めて描画する
   *
   * @param frame 額縁
   * @param name ページの名前（代替テキストに使う）
   */
  const renderFrame = (frame: AlbumPageFrameLayout, name: string) => (
    <AlbumPageFrame pageSize={pageSize} frameSize={{ width: frame.width, height: frame.height }}>
      <FrameCanvas
        size={{ width: frame.width, height: frame.height }}
        backgroundColor={frame.backgroundColor}
        borderColor={frame.borderColor}
        borderWidth={frame.borderWidth}
        shadow={frame.shadow}
        label={toFrameLabel(frame, name)}
        slots={frame.slots.map((slot) => ({
          ...slot,
          photo: slot.photo ? { url: slot.photo.url, alt: slot.photo.japaneseTitle || slot.photo.englishTitle } : null,
        }))}
        texts={frame.texts.map((text) => ({
          ...text,
          fontFamily: text.fontFamily.toLowerCase() as FrameFontFamily,
          align: text.align.toLowerCase() as FrameTextAlign,
        }))}
      />
    </AlbumPageFrame>
  );

  return (
    <div className="w-full" data-testid="album-template">
      <AlbumBook
        pageSize={pageSize}
        pageCount={layout.pages.length}
        label="フォトアルバム"
        cover={
          layout.cover ? renderFrame(layout.cover.frame, "表紙") : <AlbumCover theme={theme} description={description} />
        }
        backCover={layout.backCover ? renderFrame(layout.backCover.frame, "裏表紙") : <AlbumBackCover />}
        maxHeightVh={PUBLIC_MAX_HEIGHT_VH}
        renderPage={(index) => renderFrame(layout.pages[index].frame, `${index + 1}ページ目`)}
      />
    </div>
  );
}

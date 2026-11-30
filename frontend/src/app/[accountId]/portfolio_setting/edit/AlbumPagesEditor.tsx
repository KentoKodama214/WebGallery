"use client";

import { useState } from "react";
import Link from "next/link";
import type { FrameTemplateItem } from "@/lib/api/client";
import { FRAME_MESSAGE_MAX_LENGTH } from "@/lib/frame/definition";
import {
  ALBUM_PAGE_MAX_SIZE,
  ALBUM_PAGE_SIZE_PRESETS,
  createAlbumPage,
  getPagePhotoOffsets,
  type AlbumPageValue,
  type AlbumSettingsValue,
} from "@/lib/album/settings";
import { FramePreview } from "./FramePreview";
import type { SelectedPhoto } from "./types";

interface AlbumPagesEditorProps {
  /** URLのアカウントID（額縁テンプレートの管理画面へのリンクに使う） */
  accountId: string;
  /** 編集中のアルバムの設定 */
  album: AlbumSettingsValue;
  /** アルバムの設定を変更したときに呼ぶ */
  onChange: (album: AlbumSettingsValue) => void;
  /** 選択できる額縁テンプレート（取得中は null） */
  frameTemplates: FrameTemplateItem[] | null;
  /** 額縁テンプレートの取得に失敗した場合のメッセージ */
  frameTemplatesError: string;
  /** 表示順の写真（各ページの見本に当てはめる） */
  photos: SelectedPhoto[];
}

/** 選択肢にないページのサイズを表す選択欄の値 */
const CUSTOM_PAGE_SIZE = "custom";

/**
 * アルバム型のページの編集
 *
 * ページのサイズ（全ページ共通）を選び、額縁テンプレートを選んでページを追加する（額縁定義はページへコピーするため、
 * 額縁テンプレートを後から変更・削除しても影響しない）。ページの並べ替え・削除と、ページごとのメッセージの文面の入力ができる。
 * 写真は表示順に、先頭のページの写真枠から順に当てはめる。
 */
export function AlbumPagesEditor({
  accountId,
  album,
  onChange,
  frameTemplates,
  frameTemplatesError,
  photos,
}: AlbumPagesEditorProps) {
  const [pickedFrameTemplateNo, setPickedFrameTemplateNo] = useState("");
  const { pageSize, pages } = album;
  const offsets = getPagePhotoOffsets(pages);
  const isFull = pages.length >= ALBUM_PAGE_MAX_SIZE;
  // 選択欄の値が未選択・削除済みのテンプレートの場合は、先頭のテンプレートを選んでいるものとする
  const pickedTemplate =
    frameTemplates?.find((t) => String(t.frameTemplateNo) === pickedFrameTemplateNo) ?? frameTemplates?.[0];
  const presetIndex = ALBUM_PAGE_SIZE_PRESETS.findIndex(
    (preset) => preset.size.width === pageSize.width && preset.size.height === pageSize.height
  );

  const updatePages = (next: AlbumPageValue[]) => onChange({ ...album, pages: next });

  const addPage = () => {
    if (!pickedTemplate || isFull) return;
    updatePages([...pages, createAlbumPage(pickedTemplate.frameTemplateNo, pickedTemplate.frameDefinition)]);
  };

  /**
   * ページの順を入れ替える
   *
   * @param index 移動するページの位置
   * @param offset 移動量（-1：前へ、1：後ろへ）
   */
  const movePage = (index: number, offset: -1 | 1) => {
    const target = index + offset;
    if (target < 0 || target >= pages.length) return;
    const next = [...pages];
    [next[index], next[target]] = [next[target], next[index]];
    updatePages(next);
  };

  const updateMessage = (pageIndex: number, messageIndex: number, value: string) => {
    updatePages(
      pages.map((page, i) => {
        if (i !== pageIndex) return page;
        const messages = [...page.messages];
        messages[messageIndex] = value;
        return { ...page, messages };
      })
    );
  };

  const templateName = (page: AlbumPageValue) =>
    (page.frameTemplateNo !== null &&
      frameTemplates?.find((t) => t.frameTemplateNo === page.frameTemplateNo)?.templateName) ||
    "選択時にコピーした額縁";

  return (
    <section className="flex flex-col gap-4" aria-labelledby="portfolio-album-heading">
      <h2 id="portfolio-album-heading" className="font-bold">
        アルバムのページ
      </h2>
      <div className="flex flex-wrap items-center gap-2">
        <label htmlFor="album-page-size" className="text-sm font-bold">
          ページのサイズ（片面）
        </label>
        <select
          id="album-page-size"
          value={presetIndex >= 0 ? String(presetIndex) : CUSTOM_PAGE_SIZE}
          onChange={(e) => {
            const preset = ALBUM_PAGE_SIZE_PRESETS[Number(e.target.value)];
            if (preset) onChange({ ...album, pageSize: { ...preset.size } });
          }}
          className="border border-gray-300 rounded px-2 py-1"
        >
          {ALBUM_PAGE_SIZE_PRESETS.map((preset, index) => (
            <option key={preset.label} value={String(index)}>
              {preset.label}
            </option>
          ))}
          {presetIndex < 0 && (
            <option value={CUSTOM_PAGE_SIZE}>
              保存済みのサイズ（{pageSize.width}×{pageSize.height}mm）
            </option>
          )}
        </select>
        <span className="text-xs text-gray-600">
          見開きで横に2ページ並べて表示します。ページとサイズが異なる額縁は、縦横比を保ってページの中に収めます。
        </span>
      </div>

      {frameTemplatesError ? (
        <p className="text-red-700 text-sm">{frameTemplatesError}</p>
      ) : frameTemplates === null ? (
        <p className="text-sm">額縁テンプレートを読み込み中...</p>
      ) : frameTemplates.length === 0 ? (
        <p className="text-sm text-gray-700">
          額縁テンプレートがありません。
          <Link
            href={`/${accountId}/portfolio_setting/frame_templates/edit`}
            className="text-blue-700 hover:underline"
          >
            額縁テンプレートを作成
          </Link>
          してからページを追加してください。
        </p>
      ) : null}

      {pages.length === 0 ? (
        <p className="text-sm text-gray-600">ページがありません</p>
      ) : (
        <ol className="flex flex-col gap-3">
          {pages.map((page, index) => {
            const slotCount = page.definition.slots.length;
            const offset = offsets[index];
            return (
              <li
                key={index}
                data-testid="album-page-item"
                className="flex items-start gap-3 border border-gray-200 rounded p-3"
              >
                <FramePreview
                  definition={page.definition}
                  photos={photos}
                  messages={page.messages}
                  photoOffset={offset}
                  className="w-36 flex-shrink-0 p-1"
                />
                <div className="flex-1 flex flex-col gap-2">
                  <p className="text-sm font-bold">
                    {index + 1}ページ目
                    <span className="ml-2 font-normal text-gray-600">
                      （見開きの{index % 2 === 0 ? "右" : "左"}）
                    </span>
                  </p>
                  <p className="text-sm text-gray-700">額縁：{templateName(page)}</p>
                  <p className="text-xs text-gray-600" data-testid="album-page-photos">
                    {slotCount === 0
                      ? "写真枠なし"
                      : slotCount === 1
                        ? `写真${offset + 1}枚目を当てはめます`
                        : `写真${offset + 1}〜${offset + slotCount}枚目を当てはめます`}
                  </p>
                  {page.definition.texts.map((_, messageIndex) => (
                    <div key={messageIndex} className="flex flex-col">
                      <label
                        htmlFor={`album-page-${index}-message-${messageIndex}`}
                        className="text-xs font-bold mb-1"
                      >
                        メッセージ{messageIndex + 1}
                      </label>
                      <textarea
                        id={`album-page-${index}-message-${messageIndex}`}
                        aria-label={`${index + 1}ページ目のメッセージ${messageIndex + 1}`}
                        value={page.messages[messageIndex] ?? ""}
                        maxLength={FRAME_MESSAGE_MAX_LENGTH}
                        rows={2}
                        onChange={(e) => updateMessage(index, messageIndex, e.target.value)}
                        className="w-full border border-gray-300 rounded px-3 py-2"
                      />
                    </div>
                  ))}
                </div>
                <div className="flex flex-col gap-1">
                  <button
                    type="button"
                    aria-label={`${index + 1}ページ目を前へ移動`}
                    disabled={index === 0}
                    onClick={() => movePage(index, -1)}
                    className="px-2 py-1 text-sm border rounded disabled:opacity-40"
                  >
                    ↑
                  </button>
                  <button
                    type="button"
                    aria-label={`${index + 1}ページ目を後ろへ移動`}
                    disabled={index === pages.length - 1}
                    onClick={() => movePage(index, 1)}
                    className="px-2 py-1 text-sm border rounded disabled:opacity-40"
                  >
                    ↓
                  </button>
                  <button
                    type="button"
                    aria-label={`${index + 1}ページ目を削除`}
                    onClick={() => updatePages(pages.filter((_, i) => i !== index))}
                    className="px-2 py-1 text-sm border border-red-400 text-red-700 rounded"
                  >
                    ×
                  </button>
                </div>
              </li>
            );
          })}
        </ol>
      )}

      {/* ページの追加はページの一覧の下に置く */}
      {frameTemplates !== null && frameTemplates.length > 0 && (
        <div className="flex flex-wrap items-center gap-2">
          <select
            aria-label="追加するページの額縁テンプレート"
            value={pickedTemplate ? String(pickedTemplate.frameTemplateNo) : ""}
            onChange={(e) => setPickedFrameTemplateNo(e.target.value)}
            className="border border-gray-300 rounded px-2 py-1"
          >
            {frameTemplates.map((template) => (
              <option key={template.frameTemplateNo} value={String(template.frameTemplateNo)}>
                {template.templateName}
              </option>
            ))}
          </select>
          <button
            type="button"
            onClick={addPage}
            disabled={isFull}
            className="px-4 py-2 text-sm bg-blue-700 text-white rounded hover:bg-blue-800 disabled:opacity-50"
          >
            ＋ページを追加
          </button>
          <Link
            href={`/${accountId}/portfolio_setting/frame_templates`}
            className="text-sm text-blue-700 hover:underline"
          >
            額縁テンプレートを管理
          </Link>
          <span className="text-xs text-gray-600" data-testid="album-page-count">
            {pages.length} / {ALBUM_PAGE_MAX_SIZE}ページ
            {isFull && "（上限に達したため追加できません）"}
          </span>
        </div>
      )}
      <p className="text-xs text-gray-600">
        額縁はページの追加時にこのポートフォリオへコピーされます。額縁テンプレートを後から変更しても反映されないため、変更を反映するにはページを追加し直してください。
      </p>
    </section>
  );
}

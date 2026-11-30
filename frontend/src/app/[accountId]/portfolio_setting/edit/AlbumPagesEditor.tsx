"use client";

import { useState } from "react";
import Link from "next/link";
import type { FrameTemplateItem } from "@/lib/api/client";
import { FRAME_MESSAGE_MAX_LENGTH } from "@/lib/frame/definition";
import {
  ALBUM_COVER_AUTO_MESSAGE_COUNT,
  ALBUM_PAGE_MAX_SIZE,
  ALBUM_PAGE_SIZE_PRESETS,
  countCoverSlots,
  createAlbumPage,
  getCoverMessages,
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
  /** 表示順の写真（表紙・各ページの見本に当てはめる） */
  photos: SelectedPhoto[];
  /** 入力中のテーマ（表紙の1つ目のメッセージ枠に表示する） */
  theme: string;
  /** 入力中の説明文（表紙の2つ目のメッセージ枠に表示する） */
  description: string;
}

/** 表紙の自動で入れるメッセージ枠に表示するもの（メッセージ枠の順） */
const COVER_AUTO_MESSAGE_NAMES = ["テーマ", "説明文"];

/**
 * 写真枠に当てはめる写真の説明（「写真1〜3枚目を当てはめます」など）を取得する
 *
 * @param offset 先頭の写真の位置（0始まり）
 * @param slotCount 写真枠の数
 * @returns 説明
 */
function describePhotos(offset: number, slotCount: number): string {
  if (slotCount === 0) return "写真枠なし";
  return slotCount === 1
    ? `写真${offset + 1}枚目を当てはめます`
    : `写真${offset + 1}〜${offset + slotCount}枚目を当てはめます`;
}

/** 選択肢にないページのサイズを表す選択欄の値 */
const CUSTOM_PAGE_SIZE = "custom";

/**
 * アルバム型のページの編集
 *
 * ページのサイズ（全ページ共通）を選び、額縁テンプレートを選んでページを追加する（額縁定義はページへコピーするため、
 * 額縁テンプレートを後から変更・削除しても影響しない）。ページの並べ替え・削除と、ページごとのメッセージの文面の入力ができる。
 * 表紙にも額縁テンプレートを適用でき、1つ目・2つ目のメッセージ枠にはテーマ・説明文を自動で入れる（未適用の場合は既定の表紙）。
 * 裏表紙にも額縁テンプレートを適用でき、メッセージ枠にはページと同じく入力した文面を表示する（未適用の場合は既定の裏表紙）。
 * 写真は表示順に、表紙の写真枠、先頭のページの写真枠、裏表紙の写真枠の順に当てはめる。
 */
export function AlbumPagesEditor({
  accountId,
  album,
  onChange,
  frameTemplates,
  frameTemplatesError,
  photos,
  theme,
  description,
}: AlbumPagesEditorProps) {
  const [pickedFrameTemplateNo, setPickedFrameTemplateNo] = useState("");
  const [pickedCoverTemplateNo, setPickedCoverTemplateNo] = useState("");
  const [pickedBackCoverTemplateNo, setPickedBackCoverTemplateNo] = useState("");
  const { pageSize, pages, cover, backCover } = album;
  const offsets = getPagePhotoOffsets(pages, countCoverSlots(cover));
  // 裏表紙の写真は、最後のページの写真の続きから当てはめる
  const backCoverOffset = pages.reduce(
    (sum, page) => sum + page.definition.slots.length,
    countCoverSlots(cover)
  );
  const isFull = pages.length >= ALBUM_PAGE_MAX_SIZE;
  // 選択欄の値が未選択・削除済みのテンプレートの場合は、先頭のテンプレートを選んでいるものとする
  const pickedTemplate =
    frameTemplates?.find((t) => String(t.frameTemplateNo) === pickedFrameTemplateNo) ?? frameTemplates?.[0];
  const presetIndex = ALBUM_PAGE_SIZE_PRESETS.findIndex(
    (preset) => preset.size.width === pageSize.width && preset.size.height === pageSize.height
  );

  const pickedCoverTemplate =
    frameTemplates?.find((t) => String(t.frameTemplateNo) === pickedCoverTemplateNo) ?? frameTemplates?.[0];

  const pickedBackCoverTemplate =
    frameTemplates?.find((t) => String(t.frameTemplateNo) === pickedBackCoverTemplateNo) ?? frameTemplates?.[0];

  const updatePages = (next: AlbumPageValue[]) => onChange({ ...album, pages: next });

  const applyCover = () => {
    if (!pickedCoverTemplate) return;
    onChange({
      ...album,
      cover: createAlbumPage(pickedCoverTemplate.frameTemplateNo, pickedCoverTemplate.frameDefinition),
    });
  };

  const updateCoverMessage = (messageIndex: number, value: string) => {
    if (!cover) return;
    const messages = [...cover.messages];
    messages[messageIndex] = value;
    onChange({ ...album, cover: { ...cover, messages } });
  };

  const applyBackCover = () => {
    if (!pickedBackCoverTemplate) return;
    onChange({
      ...album,
      backCover: createAlbumPage(pickedBackCoverTemplate.frameTemplateNo, pickedBackCoverTemplate.frameDefinition),
    });
  };

  const updateBackCoverMessage = (messageIndex: number, value: string) => {
    if (!backCover) return;
    const messages = [...backCover.messages];
    messages[messageIndex] = value;
    onChange({ ...album, backCover: { ...backCover, messages } });
  };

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

      <section
        className="flex flex-col gap-2 border border-gray-200 rounded p-3"
        aria-labelledby="album-cover-heading"
        data-testid="album-cover-editor"
      >
        <h3 id="album-cover-heading" className="text-sm font-bold">
          表紙
        </h3>
        {cover ? (
          <div className="flex items-start gap-3">
            <FramePreview
              definition={cover.definition}
              photos={photos}
              messages={getCoverMessages(cover, theme, description)}
              className="w-36 flex-shrink-0 p-1"
            />
            <div className="flex-1 flex flex-col gap-2">
              <p className="text-sm text-gray-700">額縁：{templateName(cover)}</p>
              <p className="text-xs text-gray-600" data-testid="album-cover-photos">
                {describePhotos(0, cover.definition.slots.length)}
              </p>
              {cover.definition.texts.map((_, messageIndex) =>
                messageIndex < ALBUM_COVER_AUTO_MESSAGE_COUNT ? (
                  <p key={messageIndex} className="text-xs text-gray-700">
                    メッセージ{messageIndex + 1}：{COVER_AUTO_MESSAGE_NAMES[messageIndex]}を表示します
                  </p>
                ) : (
                  <div key={messageIndex} className="flex flex-col">
                    <label htmlFor={`album-cover-message-${messageIndex}`} className="text-xs font-bold mb-1">
                      メッセージ{messageIndex + 1}
                    </label>
                    <textarea
                      id={`album-cover-message-${messageIndex}`}
                      aria-label={`表紙のメッセージ${messageIndex + 1}`}
                      value={cover.messages[messageIndex] ?? ""}
                      maxLength={FRAME_MESSAGE_MAX_LENGTH}
                      rows={2}
                      onChange={(e) => updateCoverMessage(messageIndex, e.target.value)}
                      className="w-full border border-gray-300 rounded px-3 py-2"
                    />
                  </div>
                )
              )}
            </div>
            <button
              type="button"
              onClick={() => onChange({ ...album, cover: null })}
              className="px-2 py-1 text-sm border border-red-400 text-red-700 rounded"
            >
              既定の表紙に戻す
            </button>
          </div>
        ) : (
          <p className="text-sm text-gray-700">
            額縁を適用していないため、テーマと説明文を載せた写真なしの既定の表紙を表示します。
          </p>
        )}
        {frameTemplates !== null && frameTemplates.length > 0 && (
          <div className="flex flex-wrap items-center gap-2">
            <select
              aria-label="表紙に適用する額縁テンプレート"
              value={pickedCoverTemplate ? String(pickedCoverTemplate.frameTemplateNo) : ""}
              onChange={(e) => setPickedCoverTemplateNo(e.target.value)}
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
              onClick={applyCover}
              className="px-4 py-2 text-sm bg-blue-700 text-white rounded hover:bg-blue-800"
            >
              {cover ? "表紙の額縁を変更" : "表紙に適用"}
            </button>
          </div>
        )}
        <p className="text-xs text-gray-600">
          表紙の1つ目のメッセージ枠にはテーマ、2つ目には説明文を表示します。写真は表示順の先頭から表紙の写真枠に当てはめ、続きを1ページ目から当てはめます。
        </p>
      </section>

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
                    {describePhotos(offset, slotCount)}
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
      <section
        className="flex flex-col gap-2 border border-gray-200 rounded p-3"
        aria-labelledby="album-back-cover-heading"
        data-testid="album-back-cover-editor"
      >
        <h3 id="album-back-cover-heading" className="text-sm font-bold">
          裏表紙
        </h3>
        {backCover ? (
          <div className="flex items-start gap-3">
            <FramePreview
              definition={backCover.definition}
              photos={photos}
              messages={backCover.messages}
              photoOffset={backCoverOffset}
              className="w-36 flex-shrink-0 p-1"
            />
            <div className="flex-1 flex flex-col gap-2">
              <p className="text-sm text-gray-700">額縁：{templateName(backCover)}</p>
              <p className="text-xs text-gray-600" data-testid="album-back-cover-photos">
                {describePhotos(backCoverOffset, backCover.definition.slots.length)}
              </p>
              {backCover.definition.texts.map((_, messageIndex) => (
                <div key={messageIndex} className="flex flex-col">
                  <label htmlFor={`album-back-cover-message-${messageIndex}`} className="text-xs font-bold mb-1">
                    メッセージ{messageIndex + 1}
                  </label>
                  <textarea
                    id={`album-back-cover-message-${messageIndex}`}
                    aria-label={`裏表紙のメッセージ${messageIndex + 1}`}
                    value={backCover.messages[messageIndex] ?? ""}
                    maxLength={FRAME_MESSAGE_MAX_LENGTH}
                    rows={2}
                    onChange={(e) => updateBackCoverMessage(messageIndex, e.target.value)}
                    className="w-full border border-gray-300 rounded px-3 py-2"
                  />
                </div>
              ))}
            </div>
            <button
              type="button"
              onClick={() => onChange({ ...album, backCover: null })}
              className="px-2 py-1 text-sm border border-red-400 text-red-700 rounded"
            >
              既定の裏表紙に戻す
            </button>
          </div>
        ) : (
          <p className="text-sm text-gray-700">額縁を適用していないため、写真なしの既定の裏表紙を表示します。</p>
        )}
        {frameTemplates !== null && frameTemplates.length > 0 && (
          <div className="flex flex-wrap items-center gap-2">
            <select
              aria-label="裏表紙に適用する額縁テンプレート"
              value={pickedBackCoverTemplate ? String(pickedBackCoverTemplate.frameTemplateNo) : ""}
              onChange={(e) => setPickedBackCoverTemplateNo(e.target.value)}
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
              onClick={applyBackCover}
              className="px-4 py-2 text-sm bg-blue-700 text-white rounded hover:bg-blue-800"
            >
              {backCover ? "裏表紙の額縁を変更" : "裏表紙に適用"}
            </button>
          </div>
        )}
        <p className="text-xs text-gray-600">
          写真は最後のページの続きから裏表紙の写真枠に当てはめます。
        </p>
      </section>

      <p className="text-xs text-gray-600">
        額縁はページの追加時にこのポートフォリオへコピーされます。額縁テンプレートを後から変更しても反映されないため、変更を反映するにはページを追加し直してください。
      </p>
    </section>
  );
}

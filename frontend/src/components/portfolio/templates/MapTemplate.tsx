"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import type { MapLayout, MapPhoto } from "@/lib/portfolio-api/types";
import { PortfolioMap } from "@/components/map/PortfolioMap";
import { PortfolioPhotoImage } from "../PortfolioPhotoImage";

/** キャプションを省略せずに表示する最大文字数（超える場合は「続きを読む」で全文を表示する） */
export const CAPTION_PREVIEW_LENGTH = 30;

/**
 * 撮影日時を表示用に整形する
 *
 * `photoAt` は「撮影された壁時計時刻」（日本時間）を表すため、閲覧者のタイムゾーンへ変換せず
 * ISO 文字列の日時部分をそのまま整形する（写真詳細画面と同じ形式）。
 *
 * @param photoAt 撮影日時（ISO 8601）
 * @returns 「YYYY/MM/DD HH:mm」形式の文字列（解釈できない場合は空文字）
 */
function formatPhotoAt(photoAt: string): string {
  const match = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/.exec(photoAt);
  if (!match) return "";
  const [, year, month, day, hour, minute] = match;
  return `${year}/${month}/${day} ${hour}:${minute}`;
}

/**
 * 写真のキャプション
 *
 * {@link CAPTION_PREVIEW_LENGTH} 文字を超える場合は先頭だけを表示し、「続きを読む」を押すと全文を表示する。
 * 文字数は絵文字等のサロゲートペアを1文字として数える。
 */
function MapPhotoCaption({ caption }: { caption: string }) {
  const [isExpanded, setIsExpanded] = useState(false);
  const chars = Array.from(caption);
  const isLong = chars.length > CAPTION_PREVIEW_LENGTH;
  const text = isLong && !isExpanded ? `${chars.slice(0, CAPTION_PREVIEW_LENGTH).join("")}…` : caption;

  return (
    <p className="text-sm text-gray-800 whitespace-pre-wrap break-words" data-testid="map-photo-caption">
      {text}
      {isLong && !isExpanded && (
        <>
          {" "}
          <button
            type="button"
            onClick={() => setIsExpanded(true)}
            className="text-blue-700 underline hover:text-blue-900"
          >
            続きを読む
          </button>
        </>
      )}
    </p>
  );
}

/**
 * パネルに並べる写真1枚分（写真・タイトル・撮影日時・キャプション）
 */
function MapPhotoItem({ photo }: { photo: MapPhoto }) {
  const photoAt = formatPhotoAt(photo.photoAt);
  return (
    <figure className="m-0 flex flex-col gap-1">
      <PortfolioPhotoImage photo={photo} className="w-full h-auto object-contain rounded" />
      <figcaption className="flex flex-col gap-1">
        <span className="text-base text-gray-700">{photo.japaneseTitle || photo.englishTitle}</span>
        {photoAt && (
          <span className="text-xs text-gray-700">
            撮影日時：<time dateTime={photo.photoAt}>{photoAt}</time>
          </span>
        )}
        {photo.caption && <MapPhotoCaption caption={photo.caption} />}
      </figcaption>
    </figure>
  );
}

/**
 * 地図型テンプレート
 *
 * 写真に登録された撮影場所をもとに日本地図上にピンを立て、ピンを選ぶと地図の右側から写真のパネルが
 * スライドして出てくる。パネルにはその場所で撮影した写真を、撮影日時・キャプションとともに縦に並べ、
 * パネルの中をスクロールして見られる。キャプションが長い場合は「続きを読む」で全文を表示する。
 * パネルは×ボタン（またはEscキー）で閉じる。同じ撮影地点の写真は1本のピンにまとまっている。
 */
export function MapTemplate({ layout }: { layout: MapLayout }) {
  // 選択中のピン（パネルを閉じている間は null）
  const [selectedIndex, setSelectedIndex] = useState<number | null>(null);
  // パネルに表示するピン。閉じるアニメーションの間も内容を残すため、閉じても最後に選んだピンを保持する
  const [shownIndex, setShownIndex] = useState<number | null>(null);
  const wrapperRef = useRef<HTMLDivElement>(null);
  const panelRef = useRef<HTMLElement>(null);
  const photoListRef = useRef<HTMLDivElement>(null);
  const closeButtonRef = useRef<HTMLButtonElement>(null);

  const isOpen = selectedIndex !== null;
  const shown = shownIndex === null ? null : (layout.pins[shownIndex] ?? null);

  const handleSelect = useCallback((index: number) => {
    setSelectedIndex(index);
    setShownIndex(index);
  }, []);

  // パネルを閉じ、フォーカスを地図へ戻す（閉じたパネルは操作できなくなるため）
  const handleClose = useCallback(() => {
    setSelectedIndex(null);
    wrapperRef.current?.querySelector<HTMLElement>('[data-testid="portfolio-map"]')?.focus({ preventScroll: true });
  }, []);

  // ピンの地図上の位置がパネルに隠れないよう、地図にパネルの幅を伝える
  const getPanelWidth = useCallback(() => panelRef.current?.offsetWidth ?? 0, []);

  // ピンを選んだら、写真を先頭から見られるようにし、×ボタンへフォーカスを移す
  useEffect(() => {
    if (selectedIndex === null) return;
    if (photoListRef.current) photoListRef.current.scrollTop = 0;
    closeButtonRef.current?.focus({ preventScroll: true });
  }, [selectedIndex]);

  if (layout.pins.length === 0) {
    return (
      <p className="text-gray-700" data-testid="map-template-empty">
        地図に表示できる写真がありません
      </p>
    );
  }

  return (
    <div className="flex flex-col gap-2" data-testid="map-template">
      <p className="text-sm text-gray-700">地図のピンを選ぶと、その場所で撮影した写真を表示します</p>
      <div ref={wrapperRef} className="relative overflow-hidden rounded">
        <PortfolioMap
          pins={layout.pins}
          selectedIndex={selectedIndex}
          onSelect={handleSelect}
          getRightInset={getPanelWidth}
        />

        <aside
          ref={panelRef}
          aria-label={shown ? `${shown.locationName}で撮影した写真` : "撮影地の写真"}
          inert={!isOpen}
          data-testid="map-photo-panel"
          data-state={isOpen ? "open" : "closed"}
          onKeyDown={(event) => {
            if (event.key === "Escape") handleClose();
          }}
          className={`absolute inset-y-0 right-0 z-[1000] flex w-full sm:w-1/3 sm:min-w-72 flex-col bg-white shadow-xl transition-transform duration-300 ease-out motion-reduce:transition-none ${
            isOpen ? "translate-x-0" : "translate-x-full"
          }`}
        >
          <div className="flex items-start justify-between gap-2 border-b border-gray-200 px-4 py-3">
            <div className="min-w-0">
              <h2 className="text-lg font-bold break-words">{shown?.locationName}</h2>
              {shown && <p className="text-sm text-gray-700">{shown.photos.length}枚の写真</p>}
            </div>
            <button
              ref={closeButtonRef}
              type="button"
              aria-label="閉じる"
              onClick={handleClose}
              className="shrink-0 w-9 h-9 flex items-center justify-center rounded-full text-2xl leading-none text-gray-700 hover:bg-gray-100"
            >
              <span aria-hidden="true">×</span>
            </button>
          </div>
          {/* キーボードでもスクロールできるよう、写真の一覧にフォーカスできるようにする */}
          <div
            ref={photoListRef}
            tabIndex={0}
            data-testid="map-photo-list"
            className="flex-1 overflow-y-auto px-4 py-3 flex flex-col gap-4"
          >
            {shown?.photos.map((photo) => (
              <MapPhotoItem key={photo.photoNo} photo={photo} />
            ))}
          </div>
        </aside>
      </div>
    </div>
  );
}

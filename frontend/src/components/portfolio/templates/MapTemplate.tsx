"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import type { MapLayout } from "@/lib/portfolio-api/types";
import { PortfolioMap } from "@/components/map/PortfolioMap";
import { PortfolioPhotoImage } from "../PortfolioPhotoImage";

/**
 * 地図型テンプレート
 *
 * 写真に登録された撮影場所をもとに日本地図上にピンを立て、ピンを選ぶと地図の右側から写真のパネルが
 * スライドして出てくる。パネルにはその場所で撮影した写真を縦に並べ、パネルの中をスクロールして見られる。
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
              <figure key={photo.photoNo} className="m-0 flex flex-col gap-1">
                <PortfolioPhotoImage photo={photo} className="w-full h-auto object-contain rounded" />
                <figcaption className="text-sm text-gray-700">{photo.japaneseTitle || photo.englishTitle}</figcaption>
              </figure>
            ))}
          </div>
        </aside>
      </div>
    </div>
  );
}

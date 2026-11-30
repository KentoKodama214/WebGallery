"use client";

import { useEffect, useRef } from "react";
import "leaflet/dist/leaflet.css";
import type { MapPin } from "@/lib/portfolio-api/types";

/**
 * 地図を動かせる範囲（日本周辺。南西端・北東端の緯度・経度）
 *
 * 沖縄・小笠原・南鳥島まで含める。範囲外の撮影地点のピンも立てるが、地図はこの範囲から外へは動かせない
 */
export const JAPAN_MAX_BOUNDS: [[number, number], [number, number]] = [
  [20, 122],
  [46, 154],
];

/** 初期表示の範囲（北海道〜沖縄の主な島が収まる範囲） */
export const JAPAN_INITIAL_BOUNDS: [[number, number], [number, number]] = [
  [24, 123],
  [46, 146],
];

/** 地図の最小ズーム（日本全体より引いて表示できないようにする） */
const MIN_ZOOM = 4;

/** 地図の最大ズーム（OpenStreetMap のタイルの上限） */
const MAX_ZOOM = 19;

/**
 * ピンのSVGアイコン（標準のマーカー画像はバンドラー経由の読み込み設定が必要なためdivIconで代替する）
 *
 * @param selected 選択中のピンか（選択中は色を変えて目立たせる）
 * @returns アイコンのHTML
 */
function pinIconHtml(selected: boolean): string {
  const color = selected ? "#1d4ed8" : "#e11d48";
  return `<svg width="24" height="32" viewBox="0 0 24 32" xmlns="http://www.w3.org/2000/svg" aria-hidden="true">
  <path d="M12 0C5.4 0 0 5.4 0 12c0 9 12 20 12 20s12-11 12-20c0-6.6-5.4-12-12-12z" fill="${color}"/>
  <circle cx="12" cy="12" r="5" fill="#fff"/>
</svg>`;
}

interface PortfolioMapProps {
  /** 地図に立てるピン */
  pins: MapPin[];
  /** 選択中のピンの添字（未選択は null） */
  selectedIndex: number | null;
  /** ピンを選んだときに呼ばれる */
  onSelect: (index: number) => void;
  /**
   * 地図の右端に重ねて表示するもの（写真のパネル等）の幅（px）を返す。
   * 選んだピンがその下に隠れる場合は、隠れていない範囲の中央へピンが来るよう地図を動かす
   */
  getRightInset?: () => number;
}

/**
 * 地図型のポートフォリオの地図（OpenStreetMap / Leaflet使用）
 *
 * 撮影地点ごとにピンを立て、ピンのクリックで選択を通知する。地図は日本周辺の範囲だけを動かせる。
 * ピンを選んだときの写真の表示は呼び出し元が行う（写真のタイトル等のユーザー入力を Leaflet のポップアップの
 * HTML に埋め込まないため）。ピンはキーボードでもフォーカスでき、Enterキーで選べる。
 */
export function PortfolioMap({ pins, selectedIndex, onSelect, getRightInset }: PortfolioMapProps) {
  const containerRef = useRef<HTMLDivElement>(null);
  const mapRef = useRef<import("leaflet").Map | null>(null);
  const markersRef = useRef<import("leaflet").Marker[]>([]);
  const onSelectRef = useRef(onSelect);
  const selectedIndexRef = useRef(selectedIndex);
  const getRightInsetRef = useRef(getRightInset);

  useEffect(() => {
    onSelectRef.current = onSelect;
    getRightInsetRef.current = getRightInset;
  }, [onSelect, getRightInset]);

  // 地図を初期化し、ピンを立てる（ピンの一覧が変わった場合は立て直す）
  useEffect(() => {
    if (!containerRef.current) return;

    let cancelled = false;
    import("leaflet").then((L) => {
      if (cancelled || !containerRef.current) return;

      const map = L.map(containerRef.current, {
        maxBounds: JAPAN_MAX_BOUNDS,
        // 範囲の端で地図が跳ね返るようにし、範囲外へ引っ張れないようにする
        maxBoundsViscosity: 1.0,
        minZoom: MIN_ZOOM,
      });
      map.fitBounds(JAPAN_INITIAL_BOUNDS);
      // 地図の右側には写真のパネルを重ねるため、OpenStreetMap の帰属表示が隠れないよう左下に置く
      map.attributionControl?.setPosition("bottomleft");
      L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
        attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
        maxZoom: MAX_ZOOM,
      }).addTo(map);

      markersRef.current = pins.map((pin, index) => {
        const marker = L.marker([pin.latitude, pin.longitude], {
          icon: L.divIcon({
            className: "",
            html: pinIconHtml(index === selectedIndexRef.current),
            iconSize: [24, 32],
            iconAnchor: [12, 32],
          }),
          title: pin.locationName,
          keyboard: true,
        }).addTo(map);
        marker.on("click", () => onSelectRef.current(index));
        return marker;
      });

      mapRef.current = map;
    });

    return () => {
      cancelled = true;
      mapRef.current?.remove();
      mapRef.current = null;
      markersRef.current = [];
    };
  }, [pins]);

  // 選択中のピンの色を変え、ピンが地図の表示範囲の外または右端に重ねたものの下にあれば、隠れていない範囲の中央へ移動する
  useEffect(() => {
    selectedIndexRef.current = selectedIndex;

    let cancelled = false;
    import("leaflet").then((L) => {
      const map = mapRef.current;
      if (cancelled || !map) return;
      markersRef.current.forEach((marker, index) => {
        marker.setIcon(
          L.divIcon({
            className: "",
            html: pinIconHtml(index === selectedIndex),
            iconSize: [24, 32],
            iconAnchor: [12, 32],
          })
        );
      });
      if (selectedIndex === null) return;
      const selected = markersRef.current[selectedIndex];
      if (!selected) return;
      const size = map.getSize();
      // 地図の全幅を覆う場合（狭い画面）は、隠れていない範囲がないため地図の全幅を基準にする
      const inset = getRightInsetRef.current?.() ?? 0;
      const visibleWidth = inset < size.x ? size.x - inset : size.x;
      const point = map.latLngToContainerPoint(selected.getLatLng());
      if (point.x < 0 || point.x > visibleWidth || point.y < 0 || point.y > size.y) {
        map.panBy([point.x - visibleWidth / 2, point.y - size.y / 2]);
      }
    });

    return () => {
      cancelled = true;
    };
  }, [selectedIndex]);

  return (
    <div
      ref={containerRef}
      role="group"
      aria-label="撮影地の地図（ピンを選ぶと、その場所で撮影した写真を表示します）"
      className="w-full h-[60vh] min-h-80 border border-gray-300 rounded"
      data-testid="portfolio-map"
    />
  );
}

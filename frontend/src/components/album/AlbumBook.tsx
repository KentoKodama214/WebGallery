"use client";

import {
  useEffect,
  useRef,
  useState,
  type CSSProperties,
  type PointerEvent,
  type ReactNode,
} from "react";
import type { FrameSize } from "@/lib/frame/definition";
import {
  buildAlbumFaces,
  describeSpread,
  getSpreadCount,
  getSpreadFaces,
  type AlbumFace,
} from "@/lib/album/spread";

/** ページを捲る向き（1：次の見開きへ、-1：前の見開きへ） */
type TurnDirection = 1 | -1;

/** 捲っている途中のページ */
interface Turn {
  direction: TurnDirection;
  /** 捲った量（0：捲る前〜1：捲り終わり） */
  progress: number;
  /** 指を離した・キーやボタンで捲った後に、動きを付けて向かう先（0：元に戻す、1：捲り切る）。ドラッグ中は null */
  target: 0 | 1 | null;
}

/** ドラッグの開始時の状態 */
interface DragStart {
  pointerId: number;
  startX: number;
  direction: TurnDirection;
  /** アルバム（見開き）の横幅（px） */
  width: number;
  /** ドラッグとみなす距離を動かしたかどうか（動かさずに離した場合は、クリックとしてそのまま捲る） */
  moved: boolean;
}

/** 1ページを捲り切るまでの時間（ms） */
const TURN_DURATION_MS = 700;

/** ドラッグとみなす移動量（px）。これ未満で離した場合はクリックとして扱う */
const DRAG_THRESHOLD_PX = 4;

/** 指を離したときに捲り切る、捲った量の下限（これ未満は元に戻す） */
const TURN_COMPLETE_PROGRESS = 0.25;

/**
 * アルバムの縦幅の上限の既定値（画面の縦幅に対する比率）。縦長のページでも、見開き全体と下の＜＞ボタンが
 * 周りの見出し等と合わせて画面に収まるようにする（78 では 1024×768・1280×900 でボタンが画面外に出た）
 */
const DEFAULT_MAX_HEIGHT_VH = 70;

interface AlbumBookProps {
  /** ページのサイズ（mm。全ページ共通。見開きの縦横比に使う） */
  pageSize: FrameSize;
  /** ページ数 */
  pageCount: number;
  /**
   * ページの中身を描画する（ページの位置は0始まり）
   *
   * 100ページまでのアルバムでも表示中の見開きと捲っている紙の裏表だけを描画するよう、要素ではなく関数で受け取る
   */
  renderPage: (pageIndex: number) => ReactNode;
  /** アルバム全体の名前（読み上げ用） */
  label: string;
  /** 表紙（指定した場合は、1ページ目の前に写真なしの表紙を置く） */
  cover?: ReactNode;
  /** 裏表紙（指定した場合は、最後のページの後に写真なしの裏表紙を置く） */
  backCover?: ReactNode;
  /** ページ（紙）の色 */
  pageColor?: string;
  /** アルバムの縦幅の上限（画面の縦幅に対する比率。周りに置く要素の量に合わせて変える） */
  maxHeightVh?: number;
  testId?: string;
}

/**
 * 捲った量から、捲っている紙の傾き（度）を取得する
 *
 * 次の見開きへは右ページをのど（左端）を軸に左へ、前の見開きへは左ページをのど（右端）を軸に右へ倒す。
 *
 * @param direction 捲る向き
 * @param progress 捲った量（0〜1）
 * @returns rotateY の角度（度）
 */
function toAngle(direction: TurnDirection, progress: number): number {
  return direction === 1 ? -180 * progress : 180 * progress;
}

/**
 * 動きを付けてページを捲れるかどうかを判定する
 *
 * 動きを減らす設定の場合・Web Animations API がない環境（テスト環境等）では、動きを付けずに捲る。
 *
 * @param element 捲る紙の要素
 * @returns 動きを付けられる場合、true
 */
function canAnimate(element: HTMLElement | null): element is HTMLElement {
  if (!element || typeof element.animate !== "function") return false;
  const reduceMotion =
    typeof window.matchMedia === "function" && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  return !reduceMotion;
}

/**
 * 入力欄にフォーカスがあるかどうかを判定する（入力中の ←→ キーでページを捲らないため）
 *
 * @param target キー操作の対象
 * @returns 入力欄の場合、true
 */
function isEditableTarget(target: EventTarget | null): boolean {
  if (!(target instanceof HTMLElement)) return false;
  return target.isContentEditable || ["INPUT", "TEXTAREA", "SELECT"].includes(target.tagName);
}

/**
 * 見開きのフォトアルバム
 *
 * ページを見開きで並べ、ページの端をドラッグする・←→キーを押す・＜＞ボタンを押すと、動きを付けてページを捲る。
 * 捲っている紙は、表に捲る前のページ、裏に捲った先のページを貼り合わせ、のどを軸に回転させて描画する
 * （紙の下には、捲った先の見開きのもう片側のページを先に描画しておく）。
 * 横長の見開きで見せるため PC・タブレットでの閲覧を想定し、狭い画面では画面の横幅に合わせて縮小する。
 * 表紙（`cover`）を指定した場合は、最初の見開きの右に表紙だけを置き、表紙を捲ると表紙の裏（左）と1ページ目（右）が開く。
 * 裏表紙（`backCover`）を指定した場合は、最後のページの後に捲ると、最後の見開きの左に裏表紙だけを置く。
 */
export function AlbumBook({
  pageSize,
  pageCount,
  renderPage,
  label,
  cover,
  backCover,
  pageColor = "#ffffff",
  maxHeightVh = DEFAULT_MAX_HEIGHT_VH,
  testId = "album-book",
}: AlbumBookProps) {
  // 表紙・ページ・裏表紙を実物のアルバムの順に並べた面（ページがなくても表紙・裏表紙は表示する）
  const faces = buildAlbumFaces(pageCount, { cover: cover !== undefined, backCover: backCover !== undefined });
  const spreadCount = getSpreadCount(faces.length);
  const [spread, setSpread] = useState(0);
  const [turn, setTurn] = useState<Turn | null>(null);
  const bookRef = useRef<HTMLDivElement>(null);
  const leafRef = useRef<HTMLDivElement>(null);
  const dragRef = useRef<DragStart | null>(null);

  // ページを減らした場合（編集画面のプレビュー等）は、最後の見開きに収める
  const currentSpread = Math.min(spread, Math.max(spreadCount - 1, 0));
  const canTurn = (direction: TurnDirection) =>
    direction === 1 ? currentSpread < spreadCount - 1 : currentSpread > 0;

  /**
   * 捲る途中の紙を、捲り切る・元に戻す（動きは紙の描画後に effect で付ける）
   *
   * @param next 捲る途中の紙
   * @param target 0：元に戻す、1：捲り切る
   */
  const settle = (next: Turn, target: 0 | 1) => {
    setTurn({ ...next, target });
  };

  /**
   * キー・ボタン・クリックで、動きを付けて1見開き捲る（捲っている間は受け付けない）
   *
   * @param direction 捲る向き
   */
  const turnPage = (direction: TurnDirection) => {
    if (turn !== null || !canTurn(direction)) return;
    settle({ direction, progress: 0, target: null }, 1);
  };

  // キー操作のハンドラから最新の turnPage を呼ぶ（キーの購読を描画のたびに張り直さない）
  const turnPageRef = useRef(turnPage);
  useEffect(() => {
    turnPageRef.current = turnPage;
  });

  // 捲り切る・元に戻す動き（紙の描画後に開始し、終わったら見開きを切り替える）
  useEffect(() => {
    if (turn === null || turn.target === null) return;
    const leaf = leafRef.current;
    const { direction, progress, target } = turn;
    const finish = () => {
      if (target === 1) setSpread(currentSpread + direction);
      setTurn(null);
    };
    if (!canAnimate(leaf)) {
      // 動きを付けられない場合は、動きなしで切り替える（effect の中で同期的に状態を変えない）
      const id = window.setTimeout(finish, 0);
      return () => window.clearTimeout(id);
    }
    const animation = leaf.animate(
      [
        { transform: `rotateY(${toAngle(direction, progress)}deg)` },
        { transform: `rotateY(${toAngle(direction, target)}deg)` },
      ],
      {
        duration: Math.max(TURN_DURATION_MS * Math.abs(target - progress), 120),
        easing: "cubic-bezier(0.3, 0.7, 0.4, 1)",
        fill: "forwards",
      }
    );
    animation.onfinish = finish;
    return () => {
      animation.onfinish = null;
      animation.cancel();
    };
  }, [turn, currentSpread]);

  // ←→キーで捲る（入力欄での操作・修飾キー付きの操作は除く）
  useEffect(() => {
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.defaultPrevented || event.altKey || event.ctrlKey || event.metaKey || event.shiftKey) return;
      if (isEditableTarget(event.target)) return;
      if (event.key === "ArrowRight") {
        event.preventDefault();
        turnPageRef.current(1);
      } else if (event.key === "ArrowLeft") {
        event.preventDefault();
        turnPageRef.current(-1);
      }
    };
    document.addEventListener("keydown", handleKeyDown);
    return () => document.removeEventListener("keydown", handleKeyDown);
  }, []);

  const handlePointerDown = (event: PointerEvent<HTMLDivElement>) => {
    if (turn !== null || event.button !== 0 || !bookRef.current) return;
    const rect = bookRef.current.getBoundingClientRect();
    // 右半分は次へ、左半分は前へ捲る
    const direction: TurnDirection = event.clientX - rect.left >= rect.width / 2 ? 1 : -1;
    if (!canTurn(direction)) return;
    dragRef.current = {
      pointerId: event.pointerId,
      startX: event.clientX,
      direction,
      width: rect.width,
      moved: false,
    };
    bookRef.current.setPointerCapture?.(event.pointerId);
  };

  const handlePointerMove = (event: PointerEvent<HTMLDivElement>) => {
    const drag = dragRef.current;
    if (!drag || drag.pointerId !== event.pointerId) return;
    // 次へは左へ、前へは右へ動かした量を、見開きの横幅に対する比率にする（ページの端からのどを越えて反対の端まで動かすと捲り切る）
    const distance = (drag.startX - event.clientX) * drag.direction;
    if (!drag.moved && Math.abs(distance) < DRAG_THRESHOLD_PX) return;
    drag.moved = true;
    const progress = Math.min(Math.max(distance / drag.width, 0), 1);
    setTurn({ direction: drag.direction, progress, target: null });
  };

  const handlePointerUp = (event: PointerEvent<HTMLDivElement>) => {
    const drag = dragRef.current;
    if (!drag || drag.pointerId !== event.pointerId) return;
    dragRef.current = null;
    if (!drag.moved) {
      // 動かさずに離した場合は、押した側へ捲る
      turnPage(drag.direction);
      return;
    }
    if (turn === null) return;
    settle(turn, turn.progress >= TURN_COMPLETE_PROGRESS ? 1 : 0);
  };

  const handlePointerCancel = (event: PointerEvent<HTMLDivElement>) => {
    const drag = dragRef.current;
    if (!drag || drag.pointerId !== event.pointerId) return;
    dragRef.current = null;
    if (turn !== null) settle(turn, 0);
  };

  if (faces.length === 0) {
    return <p className="text-center text-gray-700">ページがありません</p>;
  }

  const sidesOf = (index: number) => getSpreadFaces(faces, index);
  const current = sidesOf(currentSpread);
  // 紙の下に描画するページ（捲っている間は、捲った先の見開きのうち紙に隠れない側を先に見せる）
  const base =
    turn === null
      ? current
      : turn.direction === 1
        ? { left: current.left, right: sidesOf(currentSpread + 1).right }
        : { left: sidesOf(currentSpread - 1).left, right: current.right };
  // 捲っている紙の表（捲る前のページ）と裏（捲った先のページ）
  const leaf =
    turn === null
      ? null
      : turn.direction === 1
        ? { front: current.right, back: sidesOf(currentSpread + 1).left }
        : { front: current.left, back: sidesOf(currentSpread - 1).right };
  // 紙が垂直に近いほど濃くする影
  const leafShade = turn === null ? 0 : Math.sin(turn.progress * Math.PI) * 0.35;
  const shadeOverlay = (
    <div
      aria-hidden="true"
      className="absolute inset-0 pointer-events-none"
      style={{ backgroundColor: `rgba(0,0,0,${leafShade})` }}
    />
  );

  const bookAspect = (pageSize.width * 2) / pageSize.height;
  const pageStyle: CSSProperties = { backgroundColor: pageColor };

  /**
   * 片面（ページ・表紙・裏表紙・表紙と裏表紙の裏）を描画する
   *
   * @param content 描画する面（何もない側は null）
   * @param side 左右のどちらか（のど側に影を付ける）
   */
  const renderSide = (content: AlbumFace | null, side: "left" | "right") =>
    content === null ? null : (
      <div
        className="absolute inset-0 overflow-hidden"
        style={pageStyle}
        {...(content.kind === "page"
          ? {
              "data-testid": "album-page",
              "data-page": content.index + 1,
              "aria-label": `${content.index + 1}ページ目`,
              role: "group",
            }
          : content.kind === "cover"
            ? { "data-testid": "album-cover-side", "aria-label": "表紙", role: "group" }
            : content.kind === "backCover"
              ? { "data-testid": "album-back-cover-side", "aria-label": "裏表紙", role: "group" }
              : { "data-testid": "album-cover-back", "aria-hidden": true })}
      >
        {content.kind === "page"
          ? renderPage(content.index)
          : content.kind === "cover"
            ? cover
            : content.kind === "backCover"
              ? backCover
              : null}
        {/* のど（見開きの中央）に向かって暗くなる影 */}
        <div
          aria-hidden="true"
          className="absolute inset-y-0 pointer-events-none"
          style={{
            [side === "left" ? "right" : "left"]: 0,
            width: "8%",
            background: `linear-gradient(to ${side}, rgba(0,0,0,0.18), rgba(0,0,0,0))`,
          }}
        />
      </div>
    );

  return (
    <div
      className="flex flex-col items-center gap-3 w-full"
      role="region"
      aria-roledescription="アルバム"
      aria-label={label}
      data-testid={testId}
    >
      <div
        ref={bookRef}
        data-testid="album-spread"
        className="relative select-none"
        style={{
          width: `min(100%, ${maxHeightVh * bookAspect}vh)`,
          aspectRatio: `${bookAspect}`,
          perspective: "2500px",
          touchAction: "pan-y",
          cursor: turn ? "grabbing" : "grab",
        }}
        onPointerDown={handlePointerDown}
        onPointerMove={handlePointerMove}
        onPointerUp={handlePointerUp}
        onPointerCancel={handlePointerCancel}
      >
        <div
          className="absolute inset-y-0 left-0 w-1/2"
          style={{ boxShadow: base.left !== null ? "0 6px 18px rgba(0,0,0,0.25)" : undefined }}
        >
          {renderSide(base.left, "left")}
        </div>
        <div
          className="absolute inset-y-0 right-0 w-1/2"
          style={{ boxShadow: base.right !== null ? "0 6px 18px rgba(0,0,0,0.25)" : undefined }}
        >
          {renderSide(base.right, "right")}
        </div>
        {turn !== null && leaf !== null && (
          <div
            ref={leafRef}
            data-testid="album-leaf"
            className={`absolute inset-y-0 w-1/2 ${turn.direction === 1 ? "right-0" : "left-0"}`}
            style={{
              transformStyle: "preserve-3d",
              transformOrigin: turn.direction === 1 ? "left center" : "right center",
              transform: `rotateY(${toAngle(turn.direction, turn.progress)}deg)`,
              zIndex: 2,
            }}
          >
            {/* 表（捲る前のページ） */}
            <div className="absolute inset-0" style={{ backfaceVisibility: "hidden" }}>
              {renderSide(leaf.front, turn.direction === 1 ? "right" : "left")}
              {shadeOverlay}
            </div>
            {/* 裏（捲った先のページ）。裏返して貼り合わせる */}
            <div
              className="absolute inset-0"
              style={{ backfaceVisibility: "hidden", transform: "rotateY(180deg)" }}
            >
              {renderSide(leaf.back, turn.direction === 1 ? "left" : "right")}
              {shadeOverlay}
            </div>
          </div>
        )}
      </div>
      <div className="flex items-center gap-4">
        <button
          type="button"
          aria-label="前のページ"
          onClick={() => turnPage(-1)}
          disabled={!canTurn(-1)}
          className="w-10 h-10 rounded-full border border-gray-400 text-lg hover:bg-gray-100 disabled:opacity-40"
        >
          ＜
        </button>
        {/* 捲り終えた見開きを読み上げる */}
        <p
          className="text-sm text-gray-700 min-w-[10em] text-center"
          aria-live="polite"
          data-testid="album-page-indicator"
        >
          {describeSpread(current)} / 全{pageCount}ページ
        </p>
        <button
          type="button"
          aria-label="次のページ"
          onClick={() => turnPage(1)}
          disabled={!canTurn(1)}
          className="w-10 h-10 rounded-full border border-gray-400 text-lg hover:bg-gray-100 disabled:opacity-40"
        >
          ＞
        </button>
      </div>
    </div>
  );
}

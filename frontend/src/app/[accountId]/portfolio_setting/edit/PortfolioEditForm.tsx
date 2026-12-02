"use client";

import { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useAuth } from "@/lib/auth/AuthProvider";
import {
  deletePortfolio,
  getFrameTemplateList,
  getPortfolioDetail,
  getPortfolioTemplateList,
  savePortfolio,
  updatePortfolioStatus,
  type FrameTemplateItem,
  type PortfolioDetail,
  type PortfolioSaveData,
  type PortfolioStatusKbn,
  type PortfolioTemplateKbn,
  type PortfolioTemplateList,
} from "@/lib/api/client";
import { ModalDialog } from "@/components/ui/ModalDialog";
import { sanitizeImageUrl } from "@/lib/url";
import {
  PORTFOLIO_DESCRIPTION_MAX_LENGTH,
  PORTFOLIO_TAG_MAX_SIZE,
  PORTFOLIO_THEME_MAX_LENGTH,
  TAG_NAME_MAX_LENGTH,
} from "@/lib/validation";
import {
  FRAME_MESSAGE_MAX_LENGTH,
  parseFrameDefinition,
  toFrameDefinitionJson,
  type FrameDefinition,
} from "@/lib/frame/definition";
import {
  DEFAULT_ALBUM_PAGE_SIZE,
  countAlbumSlots,
  parseAlbumSettings,
  toAlbumSettingsJson,
  type AlbumSettingsValue,
} from "@/lib/album/settings";
import { PORTFOLIO_STATUS_LABELS, PORTFOLIO_TEMPLATE_LABELS } from "../labels";
import { AlbumPagesEditor } from "./AlbumPagesEditor";
import { AlbumPreview } from "./AlbumPreview";
import { FeaturePreview } from "./FeaturePreview";
import { FramePreview } from "./FramePreview";
import { GridPreview } from "./GridPreview";
import { PhotoPickerDialog, type PickedPhoto } from "./PhotoPickerDialog";
import {
  EMPTY_PHOTO_SETTINGS,
  GRID_ROW_PATTERN_LABELS,
  GRID_ROW_PATTERN_PHOTO_COUNT,
  DEFAULT_ASPECT_RATIO,
  DIRECTION_ASPECT_RATIOS,
  HIDDEN_BY_ADMIN_LABEL,
  HIDDEN_BY_ADMIN_PHOTO_ERROR,
  HIDDEN_BY_ADMIN_PUBLISH_ERROR,
  MAP_NO_MAPPABLE_PHOTO_ERROR,
  mapLocationWarning,
  PHOTO_SETTING_KEYS,
  type PhotoSettingValues,
  type SelectedPhoto,
} from "./types";

interface PortfolioEditFormProps {
  /** URLのアカウントID */
  accountId: string;
  /** 編集対象のポートフォリオ番号（新規作成の場合は未指定） */
  initialPortfolioNo?: number;
}

/** タグの入力値 */
interface TagInput {
  tagJapaneseName: string;
  tagEnglishName: string;
}

/** 新しく追加する行の既定の行パターン */
const DEFAULT_GRID_ROW_PATTERN = "TWO_EQUAL";

/** 公開に必要な設定が不足している場合のメッセージ（バックエンドの400と同じ文言） */
const PUBLISH_SETTINGS_ERROR =
  "公開に必要な設定が不足しています。テンプレートの設定内容を確認してください。";

/**
 * 写真のテーマの入力欄のエラーのキー
 *
 * @param photoNo 写真番号
 * @returns エラーのキー
 */
const photoThemeErrorKey = (photoNo: number) => `photo-theme-${photoNo}`;

/**
 * 写真単位の設定（JSON）を入力値に変換する。文字列以外の値・未知の項目は無視する
 *
 * @param settings ポートフォリオ詳細APIの写真単位の設定
 * @returns 入力値
 */
function toPhotoSettingValues(settings: Record<string, unknown>): PhotoSettingValues {
  const values = { ...EMPTY_PHOTO_SETTINGS };
  (Object.keys(values) as (keyof PhotoSettingValues)[]).forEach((key) => {
    const value = settings[key];
    if (typeof value === "string") values[key] = value;
  });
  return values;
}

/**
 * グリッド型のポートフォリオ単位の設定（JSON）から行パターンの一覧を取り出す
 *
 * @param templateSettings ポートフォリオ詳細APIのポートフォリオ単位の設定
 * @returns 行パターンの一覧
 */
function toGridRows(templateSettings: Record<string, unknown>): string[] {
  const rows = templateSettings.rows;
  if (!Array.isArray(rows)) return [];
  return rows
    .map((row) =>
      row && typeof row === "object" && typeof (row as { pattern?: unknown }).pattern === "string"
        ? (row as { pattern: string }).pattern
        : null
    )
    .filter((pattern): pattern is string => pattern !== null);
}

/**
 * 額縁型のポートフォリオ単位の設定（JSON）から、コピー済みの額縁定義・コピー元の額縁テンプレート番号・文面を取り出す
 *
 * @param templateKbn テンプレート区分
 * @param templateSettings ポートフォリオ詳細APIのポートフォリオ単位の設定
 * @returns 額縁型の入力値（額縁型でない・額縁定義がない場合は額縁定義が null）
 */
function toFrameSettings(templateKbn: PortfolioTemplateKbn, templateSettings: Record<string, unknown>) {
  const frame = templateSettings.frame;
  if (templateKbn !== "frame" || !frame || typeof frame !== "object") {
    return { frameDefinition: null, frameTemplateNo: null, frameMessages: [] as string[] };
  }
  const frameTemplateNo = templateSettings.frameTemplateNo;
  const messages = Array.isArray(templateSettings.messages) ? templateSettings.messages : [];
  return {
    frameDefinition: parseFrameDefinition(frame),
    frameTemplateNo: typeof frameTemplateNo === "number" ? frameTemplateNo : null,
    frameMessages: messages.map((message) => (typeof message === "string" ? message : "")),
  };
}

/**
 * 写真枠の数を数える範囲（「表紙・全ページ・裏表紙」等。額縁を適用した表紙・裏表紙を含める）を説明する
 *
 * @param album アルバムの設定
 * @returns 範囲の説明
 */
function describeAlbumSlotScope(album: AlbumSettingsValue): string {
  return [album.cover && "表紙", "全ページ", album.backCover && "裏表紙"].filter(Boolean).join("・");
}

/**
 * アルバム型のポートフォリオ単位の設定（JSON）から、ページのサイズ・ページの一覧を取り出す
 *
 * @param templateKbn テンプレート区分
 * @param templateSettings ポートフォリオ詳細APIのポートフォリオ単位の設定
 * @returns アルバム型の入力値（アルバム型でない場合は既定のページのサイズ・ページなし）
 */
function toAlbumSettings(
  templateKbn: PortfolioTemplateKbn,
  templateSettings: Record<string, unknown>
): AlbumSettingsValue {
  if (templateKbn !== "album") return { pageSize: { ...DEFAULT_ALBUM_PAGE_SIZE }, cover: null, pages: [], backCover: null };
  return parseAlbumSettings(templateSettings);
}

/**
 * ポートフォリオ詳細APIの内容を、フォームの入力値に変換する
 *
 * @param detail ポートフォリオ詳細
 * @returns フォームの入力値
 */
function toFormState(detail: PortfolioDetail) {
  return {
    portfolioNo: detail.portfolioNo,
    statusKbn: detail.statusKbn,
    theme: detail.theme,
    description: detail.description,
    templateKbn: detail.templateKbn,
    gridRows: toGridRows(detail.templateSettings),
    ...toFrameSettings(detail.templateKbn, detail.templateSettings),
    album: toAlbumSettings(detail.templateKbn, detail.templateSettings),
    photos: detail.photoList.map(
      (photo): SelectedPhoto => ({
        photoNo: photo.photoNo,
        imageFilePath: photo.imageFilePath,
        label: photo.photoJapaneseTitle || `写真${photo.photoNo}`,
        directionKbn: photo.directionKbn,
        settings: toPhotoSettingValues(photo.photoSettings),
        isHiddenByAdmin: photo.isHiddenByAdmin ?? false,
        hasLocation: photo.hasLocation ?? false,
        isLocationPublic: photo.isLocationPublic ?? false,
      })
    ),
    tags: detail.tagList.map(
      (tag): TagInput => ({
        tagJapaneseName: tag.tagJapaneseName,
        tagEnglishName: tag.tagEnglishName,
      })
    ),
  };
}

/**
 * ポートフォリオの作成・編集フォーム
 *
 * テンプレートごとに、写真単位の設定（フィーチャー型：テーマ・サブテーマ・説明。グリッド型・額縁型・アルバム型は持たない）と
 * ポートフォリオ単位の設定（グリッド型：行パターン。額縁型：額縁テンプレートの選択とメッセージの文面。
 * アルバム型：ページのサイズと、額縁テンプレートを1ページずつ当てはめたページ・ページごとのメッセージの文面）を入力する。
 * 額縁型・アルバム型は、選んだ額縁テンプレートの額縁定義をポートフォリオへコピーして保存する（テンプレートを後から変更・削除しても影響しない）。保存は常に下書きの内容として行い、
 * 公開状態は保存済みのポートフォリオに対して別途切り替える（未保存の変更がある間は切り替えさせない）。
 */
export function PortfolioEditForm({ accountId, initialPortfolioNo }: PortfolioEditFormProps) {
  const router = useRouter();
  const { user } = useAuth();
  const isOwner = !!user && user.accountId === accountId;

  const [portfolioNo, setPortfolioNo] = useState<number | undefined>(initialPortfolioNo);
  const [statusKbn, setStatusKbn] = useState<PortfolioStatusKbn>("draft");
  const [theme, setTheme] = useState("");
  const [description, setDescription] = useState("");
  const [templateKbn, setTemplateKbn] = useState<PortfolioTemplateKbn>("feature");
  const [photos, setPhotos] = useState<SelectedPhoto[]>([]);
  const [gridRows, setGridRows] = useState<string[]>([]);
  const [tags, setTags] = useState<TagInput[]>([]);
  const [templateList, setTemplateList] = useState<PortfolioTemplateList | null>(null);
  // 額縁型：ポートフォリオにコピーした額縁定義・コピー元の額縁テンプレート番号・メッセージ枠ごとの文面
  const [frameDefinition, setFrameDefinition] = useState<FrameDefinition | null>(null);
  const [frameTemplateNo, setFrameTemplateNo] = useState<number | null>(null);
  const [frameMessages, setFrameMessages] = useState<string[]>([]);
  // 額縁型：選択できる額縁テンプレート（額縁型を選んだときに取得する）と、選択欄の値
  const [frameTemplates, setFrameTemplates] = useState<FrameTemplateItem[] | null>(null);
  const [frameTemplatesError, setFrameTemplatesError] = useState("");
  const [pickedFrameTemplateNo, setPickedFrameTemplateNo] = useState("");
  // アルバム型：ページのサイズ・ページの一覧（ページごとに額縁定義のコピーとメッセージの文面を持つ）
  const [album, setAlbum] = useState<AlbumSettingsValue>({
    pageSize: { ...DEFAULT_ALBUM_PAGE_SIZE },
    cover: null,
    pages: [],
    backCover: null,
  });

  const [isLoading, setIsLoading] = useState(initialPortfolioNo !== undefined);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);
  // 保存後に入力内容を変更したかどうか（未保存の変更がある間は公開状態を切り替えさせない）
  const [isDirty, setIsDirty] = useState(initialPortfolioNo === undefined);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [submitError, setSubmitError] = useState("");
  // 登録・更新・公開状態の切り替えの結果。空でない間は通知ダイアログを開く
  const [successMessage, setSuccessMessage] = useState("");
  const [showPicker, setShowPicker] = useState(false);
  const [showDeleteConfirm, setShowDeleteConfirm] = useState(false);
  const [showPreview, setShowPreview] = useState(false);
  const [deleteError, setDeleteError] = useState("");
  // 取得リクエストの世代。後着レスポンスが入力中の内容を上書きする競合を防ぐ
  const loadSeqRef = useRef(0);
  // このフォームで新規登録したポートフォリオ番号。登録後の編集用URLへの切り替えでは、
  // フォームが保存済みの内容を保持しているため読み込み直さない（読み込みの応答が、
  // その間に切り替えた公開状態などを登録直後の内容で上書きするのを防ぐ）
  const registeredPortfolioNoRef = useRef<number | undefined>(undefined);

  // 編集時は登録済みの内容を読み込む
  useEffect(() => {
    if (!isOwner || initialPortfolioNo === undefined) return;
    if (initialPortfolioNo === registeredPortfolioNoRef.current) return;
    const seq = ++loadSeqRef.current;
    const load = async () => {
      try {
        const detail = await getPortfolioDetail(accountId, initialPortfolioNo);
        if (loadSeqRef.current !== seq) return;
        const form = toFormState(detail);
        setPortfolioNo(form.portfolioNo);
        setStatusKbn(form.statusKbn);
        setTheme(form.theme);
        setDescription(form.description);
        setTemplateKbn(form.templateKbn);
        setGridRows(form.gridRows);
        setFrameDefinition(form.frameDefinition);
        setFrameTemplateNo(form.frameTemplateNo);
        setFrameMessages(form.frameMessages);
        setAlbum(form.album);
        setPhotos(form.photos);
        setTags(form.tags);
        setIsDirty(false);
      } catch (err) {
        if (loadSeqRef.current !== seq) return;
        setLoadError(err instanceof Error ? err.message : "エラーが発生しました");
      } finally {
        if (loadSeqRef.current === seq) setIsLoading(false);
      }
    };
    load();
    return () => {
      loadSeqRef.current++;
    };
  }, [isOwner, accountId, initialPortfolioNo]);

  // テンプレート・行パターンの一覧（取得失敗時は定義済みの既定値で表示を続ける）
  useEffect(() => {
    if (!isOwner) return;
    let cancelled = false;
    getPortfolioTemplateList()
      .then((data) => {
        if (!cancelled) setTemplateList(data);
      })
      .catch(() => {
        // 表示名・選択肢は画面側の既定値で代替できるため、通知しない
      });
    return () => {
      cancelled = true;
    };
  }, [isOwner]);

  // 額縁テンプレートの一覧（額縁型・アルバム型を選んだときに一度だけ取得する）
  useEffect(() => {
    if (!isOwner || (templateKbn !== "frame" && templateKbn !== "album") || frameTemplates !== null) return;
    let cancelled = false;
    getFrameTemplateList(accountId)
      .then((data) => {
        if (cancelled) return;
        setFrameTemplates(data.frameTemplateList);
        // コピー元の額縁テンプレートが残っていればそれを、削除済み・未選択であれば先頭を選んでおく
        const applied = data.frameTemplateList.find((t) => t.frameTemplateNo === frameTemplateNo);
        const initial = applied ?? data.frameTemplateList[0];
        if (initial) setPickedFrameTemplateNo(String(initial.frameTemplateNo));
      })
      .catch((err) => {
        if (!cancelled) setFrameTemplatesError(err instanceof Error ? err.message : "エラーが発生しました");
      });
    return () => {
      cancelled = true;
    };
  }, [isOwner, accountId, templateKbn, frameTemplates, frameTemplateNo]);

  /** 入力内容を変更したことを記録する */
  const markDirty = () => {
    setIsDirty(true);
  };

  const templateOptions: { templateKbn: PortfolioTemplateKbn; displayName: string }[] =
    templateList?.templateList ??
    (Object.keys(PORTFOLIO_TEMPLATE_LABELS) as PortfolioTemplateKbn[]).map((kbn) => ({
      templateKbn: kbn,
      displayName: PORTFOLIO_TEMPLATE_LABELS[kbn],
    }));
  const rowPatternOptions =
    templateList?.gridRowPatternList ??
    Object.keys(GRID_ROW_PATTERN_PHOTO_COUNT).map((pattern) => ({
      pattern,
      displayName: GRID_ROW_PATTERN_LABELS[pattern],
      photoCount: GRID_ROW_PATTERN_PHOTO_COUNT[pattern],
    }));
  const rowPhotoCount = (pattern: string): number =>
    rowPatternOptions.find((option) => option.pattern === pattern)?.photoCount ??
    GRID_ROW_PATTERN_PHOTO_COUNT[pattern] ??
    0;
  const gridTotalPhotoCount = gridRows.reduce((sum, pattern) => sum + rowPhotoCount(pattern), 0);

  /**
   * 選んだ額縁テンプレートの額縁定義をポートフォリオへコピーする
   *
   * 入力済みの文面は、メッセージ枠の順に引き継ぐ（メッセージ枠が減った分は捨てる）。
   */
  const applyFrameTemplate = () => {
    const template = frameTemplates?.find((t) => String(t.frameTemplateNo) === pickedFrameTemplateNo);
    if (!template) return;
    const definition = parseFrameDefinition(template.frameDefinition);
    markDirty();
    setFrameDefinition(definition);
    setFrameTemplateNo(template.frameTemplateNo);
    setFrameMessages((prev) => definition.texts.map((_, index) => prev[index] ?? ""));
    setErrors((prev) => {
      const next = { ...prev };
      delete next.frame;
      return next;
    });
  };

  const frameSlotCount = frameDefinition?.slots.length ?? 0;
  const albumSlotCount = countAlbumSlots(album);
  /** 地図型で、地図に表示されない写真（撮影場所が未登録・位置情報が非公開）の枚数 */
  const unmappablePhotoCount = photos.filter((photo) => mapLocationWarning(photo) !== null).length;
  const appliedFrameTemplateName =
    frameTemplateNo === null
      ? undefined
      : frameTemplates?.find((t) => t.frameTemplateNo === frameTemplateNo)?.templateName;

  /**
   * 写真選択ダイアログで確定した選択を反映する
   *
   * 選択済みのままの写真は入力済みの設定を引き継ぎ、新しく選んだ写真は表示順の末尾に追加する
   * （ダイアログが返す順は、開く前の表示順＋新しく選んだ順）。選択が変わらなかった場合は未保存の変更としない。
   *
   * @param picked ダイアログで確定した写真（表示順）
   */
  const handleCompletePick = (picked: PickedPhoto[]) => {
    setShowPicker(false);
    const isUnchanged =
      picked.length === photos.length && picked.every((p, i) => p.photoNo === photos[i].photoNo);
    if (isUnchanged) return;
    markDirty();
    setPhotos((prev) =>
      picked.map(
        (p) =>
          prev.find((photo) => photo.photoNo === p.photoNo) ?? {
            ...p,
            settings: { ...EMPTY_PHOTO_SETTINGS },
          }
      )
    );
  };

  /**
   * 写真の表示順を入れ替える
   *
   * @param index 移動する写真の位置
   * @param offset 移動量（-1：上へ、1：下へ）
   */
  const movePhoto = (index: number, offset: -1 | 1) => {
    const target = index + offset;
    if (target < 0 || target >= photos.length) return;
    markDirty();
    setPhotos((prev) => {
      const next = [...prev];
      [next[index], next[target]] = [next[target], next[index]];
      return next;
    });
  };

  const removePhoto = (photoNo: number) => {
    markDirty();
    setPhotos((prev) => prev.filter((p) => p.photoNo !== photoNo));
  };

  const updatePhotoSetting = (photoNo: number, key: keyof PhotoSettingValues, value: string) => {
    markDirty();
    if (key === "theme" && errors[photoThemeErrorKey(photoNo)]) {
      // 公開に必要なテーマの警告は、入力し直したら消す
      setErrors((prev) => {
        const next = { ...prev };
        delete next[photoThemeErrorKey(photoNo)];
        return next;
      });
    }
    setPhotos((prev) =>
      prev.map((p) => (p.photoNo === photoNo ? { ...p, settings: { ...p.settings, [key]: value } } : p))
    );
  };

  /**
   * 公開に必要な設定が不足している項目のエラーを返す（バックエンドの公開時の検証と同じ条件）
   *
   * フィーチャー型は、すべての写真にテーマが必要。地図型は、地図に表示できる写真が1枚以上必要。
   * グリッド型の行の枚数の不一致は、枚数の表示で示す
   *
   * @returns 項目ごとのエラー
   */
  const collectPublishErrors = (): Record<string, string> => {
    const publishErrors: Record<string, string> = {};
    if (templateKbn === "feature") {
      photos
        .filter((photo) => !photo.settings.theme.trim())
        .forEach((photo) => {
          publishErrors[photoThemeErrorKey(photo.photoNo)] = "公開するにはテーマを入力してください";
        });
    }
    if (templateKbn === "map" && photos.length > 0 && unmappablePhotoCount === photos.length) {
      publishErrors.photos = MAP_NO_MAPPABLE_PHOTO_ERROR;
    }
    return publishErrors;
  };

  /**
   * 入力内容を検証し、エラーがあれば項目ごとのメッセージを設定する
   *
   * @param publishErrors 公開に必要な設定が不足している項目のエラー（公開中のまま保存する場合）
   * @returns エラーがない場合、true
   */
  const validate = (publishErrors: Record<string, string>): boolean => {
    const nextErrors: Record<string, string> = { ...publishErrors };
    if (!theme.trim()) {
      nextErrors.theme = "テーマを入力してください";
    }
    if (templateKbn === "frame" && frameDefinition === null) {
      // 額縁型は額縁定義を必須とする（バックエンドも400で拒否する）
      nextErrors.frame = "額縁テンプレートを選んで「この額縁を使う」を押してください";
    }
    if (photos.length === 0) {
      // 下書きでも写真のないポートフォリオは保存できない（バックエンドも400で拒否する）
      nextErrors.photos = "写真を1枚以上選択してください";
    } else if (photos.some((photo) => photo.isHiddenByAdmin)) {
      // 管理者により非公開にされた写真は公開ページに出せないため保存できない（バックエンドも400で拒否する）
      nextErrors.photos = HIDDEN_BY_ADMIN_PHOTO_ERROR;
    }
    tags.forEach((tag, index) => {
      if (!tag.tagJapaneseName.trim()) {
        nextErrors[`tag-${index}`] = "タグ（日本語）を入力してください";
      } else if (/[ 　]/.test(tag.tagJapaneseName) || /[ 　]/.test(tag.tagEnglishName)) {
        nextErrors[`tag-${index}`] = "スペースは使用できません";
      }
    });
    setErrors(nextErrors);
    return Object.keys(nextErrors).length === 0;
  };

  /** 現在のテンプレートのポートフォリオ単位の設定を組み立てる */
  const buildTemplateSettings = (): Record<string, unknown> => {
    if (templateKbn === "grid") {
      return { rows: gridRows.map((pattern) => ({ pattern })) };
    }
    if (templateKbn === "album") {
      return toAlbumSettingsJson(album);
    }
    if (templateKbn === "frame" && frameDefinition !== null) {
      return {
        ...(frameTemplateNo !== null ? { frameTemplateNo } : {}),
        frame: toFrameDefinitionJson(frameDefinition),
        messages: frameDefinition.texts.map((_, index) => frameMessages[index] ?? ""),
      };
    }
    return {};
  };

  /** 保存するリクエストを組み立てる（現在のテンプレートの項目だけを送る） */
  const buildSaveData = (): PortfolioSaveData => ({
    theme: theme.trim(),
    description,
    templateKbn,
    templateSettings: buildTemplateSettings(),
    photoList: photos.map((photo) => ({
      photoNo: photo.photoNo,
      photoSettings: Object.fromEntries(
        PHOTO_SETTING_KEYS[templateKbn]
          .map((key) => [key, photo.settings[key]] as const)
          .filter(([, value]) => value !== "")
      ),
    })),
    tagList: tags.map((tag) => ({
      tagJapaneseName: tag.tagJapaneseName.trim(),
      tagEnglishName: tag.tagEnglishName.trim(),
    })),
  });

  const handleSave = async () => {
    if (isSubmitting) return;
    setSubmitError("");
    setSuccessMessage("");
    // 公開中のまま保存する場合は、公開に必要な設定も満たしている必要がある（バックエンドも400で拒否する）
    const publishErrors =
      portfolioNo !== undefined && statusKbn === "published" ? collectPublishErrors() : {};
    if (!validate(publishErrors)) {
      if (Object.keys(publishErrors).length > 0) setSubmitError(PUBLISH_SETTINGS_ERROR);
      return;
    }
    setIsSubmitting(true);
    try {
      const result = await savePortfolio(accountId, buildSaveData(), portfolioNo);
      setIsDirty(false);
      setSuccessMessage(result.message);
      if (portfolioNo === undefined) {
        // 新規登録後は、以降の保存・公開が同じポートフォリオに対して行われるよう編集用URLへ切り替える
        registeredPortfolioNoRef.current = result.portfolioNo;
        setPortfolioNo(result.portfolioNo);
        router.replace(`/${accountId}/portfolio_setting/edit?portfolioNo=${result.portfolioNo}`);
      }
    } catch (err) {
      setSubmitError(err instanceof Error ? err.message : "エラーが発生しました");
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleChangeStatus = async (nextStatus: PortfolioStatusKbn) => {
    if (isSubmitting || portfolioNo === undefined || isDirty) return;
    setSubmitError("");
    setSuccessMessage("");
    if (nextStatus === "published") {
      if (photos.some((photo) => photo.isHiddenByAdmin)) {
        // 管理者により非公開にされた写真は公開ページに出せないため、外して保存するまで公開しない
        setErrors({ photos: HIDDEN_BY_ADMIN_PUBLISH_ERROR });
        return;
      }
      const publishErrors = collectPublishErrors();
      setErrors(publishErrors);
      if (Object.keys(publishErrors).length > 0) {
        setSubmitError(PUBLISH_SETTINGS_ERROR);
        return;
      }
    }
    setIsSubmitting(true);
    try {
      const result = await updatePortfolioStatus(accountId, portfolioNo, nextStatus);
      setStatusKbn(nextStatus);
      setSuccessMessage(result.message);
    } catch (err) {
      setSubmitError(err instanceof Error ? err.message : "エラーが発生しました");
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleDelete = async () => {
    if (isSubmitting || portfolioNo === undefined) return;
    setDeleteError("");
    setIsSubmitting(true);
    try {
      await deletePortfolio(accountId, portfolioNo);
      router.push(`/${accountId}/portfolio_setting`);
    } catch (err) {
      // 削除失敗時は確認ダイアログを開いたままエラーを通知する
      setDeleteError(err instanceof Error ? err.message : "エラーが発生しました");
      setIsSubmitting(false);
    }
  };

  // ログイン済みだが他人のポートフォリオ設定を開こうとした場合（認可はバックエンドでも実施）
  if (!isOwner) {
    return (
      <div className="min-h-[60vh] flex items-center justify-center">
        <p className="text-red-700">この操作を行う権限がありません</p>
      </div>
    );
  }

  if (isLoading) {
    return (
      <div className="min-h-[60vh] flex items-center justify-center">
        <p>読み込み中...</p>
      </div>
    );
  }

  if (loadError) {
    return (
      <div className="min-h-[60vh] flex flex-col items-center justify-center gap-4">
        <p className="text-red-700">{loadError}</p>
        <Link href={`/${accountId}/portfolio_setting`} className="text-blue-700 hover:underline">
          ポートフォリオ一覧へ戻る
        </Link>
      </div>
    );
  }

  const inputClass = "w-full border border-gray-300 rounded px-3 py-2";
  // 公開に必要な設定の不足（画面側の検証・バックエンドの400のどちらでも同じ文言）は、ボタンの下に表示する
  const isPublishSettingsError = submitError === PUBLISH_SETTINGS_ERROR;

  // プレビューは、表示する内容（フィーチャー型は写真、グリッド型は行、額縁型は額縁、アルバム型はページ）があるときだけ開ける。
  // 地図型は編集画面で撮影場所の緯度・経度を取得しないため、プレビューを持たない（公開ページで確認する）
  const canPreview =
    templateKbn === "map"
      ? false
      : templateKbn === "grid"
      ? gridRows.length > 0
      : templateKbn === "frame"
        ? frameDefinition !== null
        : templateKbn === "album"
          ? album.pages.length > 0
          : photos.length > 0;

  /** 「写真を選択」ボタン（グリッド型・額縁型・アルバム型は、行の枚数の合計・写真枠の数と写真の枚数をボタンの上に表示する） */
  const photoActions = (
    <div className="flex flex-col gap-2">
      {templateKbn === "grid" && (
        <p
          data-testid="grid-photo-count"
          className={
            gridTotalPhotoCount === photos.length && photos.length > 0
              ? "text-sm text-green-700"
              : "text-sm text-red-700"
          }
        >
          行の枚数の合計 {gridTotalPhotoCount}枚 / 写真 {photos.length}枚
          {gridTotalPhotoCount !== photos.length && "（公開するには一致させてください）"}
        </p>
      )}
      {templateKbn === "frame" && frameDefinition !== null && (
        <p
          data-testid="frame-photo-count"
          className={
            frameSlotCount === photos.length ? "text-sm text-green-700" : "text-sm text-red-700"
          }
        >
          写真枠 {frameSlotCount}枠 / 写真 {photos.length}枚
          {frameSlotCount !== photos.length && "（公開するには一致させてください）"}
        </p>
      )}
      {templateKbn === "album" && album.pages.length > 0 && (
        <p
          data-testid="album-photo-count"
          className={
            albumSlotCount === photos.length ? "text-sm text-green-700" : "text-sm text-red-700"
          }
        >
          {describeAlbumSlotScope(album)}の写真枠 {albumSlotCount}枠 / 写真 {photos.length}枚
          {albumSlotCount !== photos.length && "（公開するには一致させてください）"}
        </p>
      )}
      {templateKbn === "map" && unmappablePhotoCount > 0 && (
        <p data-testid="map-unmappable-count" className="text-sm text-red-700">
          {unmappablePhotoCount}枚の写真は地図に表示されません
          {unmappablePhotoCount === photos.length && "（公開するには、地図に表示できる写真を1枚以上選択してください）"}
        </p>
      )}
      <div>
        <button
          type="button"
          onClick={() => setShowPicker(true)}
          className="px-4 py-2 text-sm bg-blue-700 text-white rounded hover:bg-blue-800"
        >
          写真を選択
        </button>
      </div>
    </div>
  );

  return (
    <div className="flex flex-col items-center py-8 px-4">
      <div className="w-full max-w-[900px] flex flex-col gap-6">
        <Link
          href={`/${accountId}/portfolio_setting`}
          className="text-blue-700 hover:underline text-sm self-start"
        >
          &larr; ポートフォリオ一覧へ戻る
        </Link>
        <div className="flex flex-wrap justify-between items-center gap-2">
          <div className="flex items-center gap-3">
            <h1 className="text-xl font-bold">
              {portfolioNo === undefined ? "ポートフォリオ作成" : "ポートフォリオ編集"}
            </h1>
            {portfolioNo !== undefined && (
              <span
                data-testid="portfolio-status"
                className={
                  statusKbn === "published"
                    ? "inline-block px-2 py-0.5 text-xs bg-green-700 text-white rounded-full"
                    : "inline-block px-2 py-0.5 text-xs bg-gray-600 text-white rounded-full"
                }
              >
                {PORTFOLIO_STATUS_LABELS[statusKbn]}
              </span>
            )}
          </div>
          {portfolioNo !== undefined && (
            <button
              type="button"
              onClick={() => {
                setDeleteError("");
                setShowDeleteConfirm(true);
              }}
              disabled={isSubmitting}
              className="px-6 py-2 border border-red-500 text-red-700 rounded hover:bg-red-50 disabled:opacity-50"
            >
              削除
            </button>
          )}
        </div>

        {/* 基本情報（テーマ・説明文） */}
        <section className="flex flex-col gap-4">
          <div>
            <label htmlFor="portfolio-theme" className="block font-bold mb-1">
              テーマ<span className="text-red-700">*</span>
            </label>
            <input
              id="portfolio-theme"
              type="text"
              value={theme}
              maxLength={PORTFOLIO_THEME_MAX_LENGTH}
              aria-invalid={!!errors.theme}
              aria-describedby={errors.theme ? "portfolio-theme-error" : undefined}
              onChange={(e) => {
                markDirty();
                setTheme(e.target.value);
              }}
              className={inputClass}
            />
            {errors.theme && (
              <p id="portfolio-theme-error" className="text-red-700 text-sm mt-1">
                {errors.theme}
              </p>
            )}
          </div>
          <div>
            <label htmlFor="portfolio-description" className="block font-bold mb-1">
              説明文
            </label>
            <textarea
              id="portfolio-description"
              value={description}
              maxLength={PORTFOLIO_DESCRIPTION_MAX_LENGTH}
              rows={4}
              onChange={(e) => {
                markDirty();
                setDescription(e.target.value);
              }}
              className={inputClass}
            />
          </div>
        </section>

        {/* タグ */}
        <section className="flex flex-col gap-3" aria-labelledby="portfolio-tags-heading">
          <h2 id="portfolio-tags-heading" className="font-bold">
            タグ
          </h2>
          {tags.map((tag, index) => (
            <div key={index} className="flex flex-col gap-1">
              <div className="flex gap-2 items-center">
                <input
                  type="text"
                  aria-label={`タグ${index + 1}（日本語）`}
                  placeholder="日本語"
                  value={tag.tagJapaneseName}
                  maxLength={TAG_NAME_MAX_LENGTH}
                  onChange={(e) => {
                    markDirty();
                    const value = e.target.value;
                    setTags((prev) =>
                      prev.map((t, i) => (i === index ? { ...t, tagJapaneseName: value } : t))
                    );
                  }}
                  className={inputClass}
                />
                <input
                  type="text"
                  aria-label={`タグ${index + 1}（英語）`}
                  placeholder="英語"
                  value={tag.tagEnglishName}
                  maxLength={TAG_NAME_MAX_LENGTH}
                  onChange={(e) => {
                    markDirty();
                    const value = e.target.value;
                    setTags((prev) =>
                      prev.map((t, i) => (i === index ? { ...t, tagEnglishName: value } : t))
                    );
                  }}
                  className={inputClass}
                />
                <button
                  type="button"
                  aria-label={`タグ${index + 1}を削除`}
                  onClick={() => {
                    markDirty();
                    setTags((prev) => prev.filter((_, i) => i !== index));
                  }}
                  className="px-2 py-1 text-sm border border-red-400 text-red-700 rounded"
                >
                  ×
                </button>
              </div>
              {errors[`tag-${index}`] && (
                <p className="text-red-700 text-sm">{errors[`tag-${index}`]}</p>
              )}
            </div>
          ))}
          <div>
            <button
              type="button"
              disabled={tags.length >= PORTFOLIO_TAG_MAX_SIZE}
              onClick={() => {
                markDirty();
                setTags((prev) => [...prev, { tagJapaneseName: "", tagEnglishName: "" }]);
              }}
              className="px-4 py-2 text-sm bg-blue-700 text-white rounded hover:bg-blue-800 disabled:opacity-50"
            >
              ＋タグを追加
            </button>
          </div>
        </section>

        {/* テンプレート */}
        <section className="flex flex-col gap-4">
          <fieldset>
            <legend className="font-bold mb-1">テンプレート</legend>
            <div className="flex gap-6">
              {templateOptions.map((option) => (
                <label key={option.templateKbn} className="flex items-center gap-2">
                  <input
                    type="radio"
                    name="portfolio-template"
                    value={option.templateKbn}
                    checked={templateKbn === option.templateKbn}
                    onChange={() => {
                      markDirty();
                      setTemplateKbn(option.templateKbn);
                    }}
                  />
                  {option.displayName}
                </label>
              ))}
            </div>
          </fieldset>
        </section>

        {/* グリッド型の行パターン（テンプレートの下、写真より上） */}
        {templateKbn === "grid" && (
          <section className="flex flex-col gap-3" aria-labelledby="portfolio-rows-heading">
            <h2 id="portfolio-rows-heading" className="font-bold">
              行の組み合わせ
            </h2>
            <ol className="flex flex-col gap-2">
              {gridRows.map((pattern, index) => (
                <li key={index} className="flex items-center gap-2" data-testid="grid-row-item">
                  <span className="text-sm w-12">{index + 1}行目</span>
                  <select
                    aria-label={`${index + 1}行目の組み合わせ`}
                    value={pattern}
                    onChange={(e) => {
                      markDirty();
                      const value = e.target.value;
                      setGridRows((prev) => prev.map((p, i) => (i === index ? value : p)));
                    }}
                    className="border border-gray-300 rounded px-2 py-1"
                  >
                    {rowPatternOptions.map((option) => (
                      <option key={option.pattern} value={option.pattern}>
                        {option.displayName}
                      </option>
                    ))}
                  </select>
                  <button
                    type="button"
                    aria-label={`${index + 1}行目を削除`}
                    onClick={() => {
                      markDirty();
                      setGridRows((prev) => prev.filter((_, i) => i !== index));
                    }}
                    className="px-2 py-1 text-sm border border-red-400 text-red-700 rounded"
                  >
                    ×
                  </button>
                </li>
              ))}
            </ol>
            {/* 行の追加は行の一覧の下に置く */}
            <div>
              <button
                type="button"
                onClick={() => {
                  markDirty();
                  setGridRows((prev) => [...prev, DEFAULT_GRID_ROW_PATTERN]);
                }}
                className="px-4 py-2 text-sm bg-blue-700 text-white rounded hover:bg-blue-800"
              >
                ＋行を追加
              </button>
            </div>
          </section>
        )}

        {/* 額縁型の額縁テンプレートの選択・メッセージの文面（テンプレートの下、写真より上） */}
        {templateKbn === "frame" && (
          <section className="flex flex-col gap-3" aria-labelledby="portfolio-frame-heading">
            <h2 id="portfolio-frame-heading" className="font-bold">
              額縁
            </h2>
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
                してから選んでください。
              </p>
            ) : (
              <div className="flex flex-wrap items-center gap-2">
                <select
                  aria-label="額縁テンプレート"
                  value={pickedFrameTemplateNo}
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
                  onClick={applyFrameTemplate}
                  className="px-4 py-2 text-sm bg-blue-700 text-white rounded hover:bg-blue-800"
                >
                  この額縁を使う
                </button>
                <Link
                  href={`/${accountId}/portfolio_setting/frame_templates`}
                  className="text-sm text-blue-700 hover:underline"
                >
                  額縁テンプレートを管理
                </Link>
              </div>
            )}
            {errors.frame && (
              <p id="portfolio-frame-error" className="text-red-700 text-sm">
                {errors.frame}
              </p>
            )}
            {frameDefinition !== null && (
              <div className="flex flex-col gap-3">
                <p className="text-sm text-gray-700" data-testid="applied-frame">
                  使用中の額縁：{appliedFrameTemplateName ?? "選択時にコピーした額縁"}
                  <span className="block text-xs text-gray-600">
                    額縁は選択時にこのポートフォリオへコピーされます。額縁テンプレートを後から変更しても反映されないため、変更を反映するには選び直してください。
                  </span>
                </p>
                <FramePreview
                  definition={frameDefinition}
                  photos={photos}
                  messages={frameMessages}
                  className="w-full max-w-[480px] px-2 py-2"
                />
                {frameDefinition.texts.map((_, index) => (
                  <div key={index} className="flex flex-col">
                    <label htmlFor={`frame-message-${index}`} className="text-sm font-bold mb-1">
                      メッセージ{index + 1}
                    </label>
                    <textarea
                      id={`frame-message-${index}`}
                      value={frameMessages[index] ?? ""}
                      maxLength={FRAME_MESSAGE_MAX_LENGTH}
                      rows={2}
                      onChange={(e) => {
                        markDirty();
                        const value = e.target.value;
                        setFrameMessages((prev) => {
                          const next = [...prev];
                          next[index] = value;
                          return next;
                        });
                      }}
                      className={inputClass}
                    />
                  </div>
                ))}
              </div>
            )}
          </section>
        )}

        {/* アルバム型のページ（テンプレートの下、写真より上） */}
        {templateKbn === "album" && (
          <AlbumPagesEditor
            accountId={accountId}
            album={album}
            onChange={(next) => {
              markDirty();
              setAlbum(next);
            }}
            frameTemplates={frameTemplates}
            frameTemplatesError={frameTemplatesError}
            photos={photos}
            theme={theme.trim()}
            description={description}
          />
        )}

        {/* 写真（「写真を選択」は、未選択の間は見出しの下、選択後は写真の一覧の下に置く） */}
        <section className="flex flex-col gap-3" aria-labelledby="portfolio-photos-heading">
          <h2 id="portfolio-photos-heading" className="font-bold">
            写真（{photos.length}枚）
          </h2>
          {errors.photos && (
            <p id="portfolio-photos-error" className="text-red-700 text-sm">
              {errors.photos}
            </p>
          )}
          {photos.length === 0 ? (
            <>
              {photoActions}
              <p className="text-gray-600 text-sm">写真が選択されていません</p>
            </>
          ) : (
            <ol className="flex flex-col gap-3">
              {photos.map((photo, index) => {
                const src = sanitizeImageUrl(photo.imageFilePath);
                return (
                  <li
                    key={photo.photoNo}
                    data-testid="portfolio-photo-item"
                    className="flex items-start gap-3 border border-gray-200 rounded p-3"
                  >
                    {/* 枠の横幅を揃えて右側の入力欄の位置を合わせ、高さは写真の向きに合わせた縦横比で決める */}
                    <div
                      data-testid="portfolio-photo-frame"
                      style={{
                        aspectRatio: DIRECTION_ASPECT_RATIOS[photo.directionKbn] ?? DEFAULT_ASPECT_RATIO,
                      }}
                      className="w-28 flex-shrink-0 bg-gray-200 rounded overflow-hidden flex items-center justify-center"
                    >
                      {src ? (
                        <img src={src} alt={photo.label} className="w-full h-full object-cover" />
                      ) : (
                        <span className="text-xs text-gray-600">{photo.label}</span>
                      )}
                    </div>
                    <div className="flex-1 flex flex-col gap-2">
                      <p className="text-sm text-gray-600">
                        {index + 1}. {photo.label}
                      </p>
                      {photo.isHiddenByAdmin && (
                        <div
                          data-testid={`portfolio-photo-hidden-notice-${photo.photoNo}`}
                          className="flex flex-col items-start gap-1 text-sm text-red-700"
                        >
                          <span className="px-1.5 py-0.5 text-xs text-white bg-red-600 rounded">
                            {HIDDEN_BY_ADMIN_LABEL}
                          </span>
                          <p>
                            この写真は管理者により非公開にされたため、公開ページに表示されません。「×」で外してください。
                          </p>
                        </div>
                      )}
                      {templateKbn === "map" && mapLocationWarning(photo) !== null && (
                        <p
                          data-testid={`portfolio-photo-map-warning-${photo.photoNo}`}
                          className="text-sm text-red-700"
                        >
                          {mapLocationWarning(photo)}
                        </p>
                      )}
                      {templateKbn === "feature" && (
                        <>
                          <div>
                            <input
                              type="text"
                              aria-label={`${photo.label}のテーマ`}
                              placeholder="テーマ（公開時は必須）"
                              value={photo.settings.theme}
                              maxLength={PORTFOLIO_THEME_MAX_LENGTH}
                              aria-invalid={!!errors[photoThemeErrorKey(photo.photoNo)]}
                              aria-describedby={
                                errors[photoThemeErrorKey(photo.photoNo)]
                                  ? `${photoThemeErrorKey(photo.photoNo)}-error`
                                  : undefined
                              }
                              onChange={(e) => updatePhotoSetting(photo.photoNo, "theme", e.target.value)}
                              className={inputClass}
                            />
                            {errors[photoThemeErrorKey(photo.photoNo)] && (
                              <p
                                id={`${photoThemeErrorKey(photo.photoNo)}-error`}
                                className="text-red-700 text-sm mt-1"
                              >
                                {errors[photoThemeErrorKey(photo.photoNo)]}
                              </p>
                            )}
                          </div>
                          <input
                            type="text"
                            aria-label={`${photo.label}のサブテーマ`}
                            placeholder="サブテーマ"
                            value={photo.settings.subTheme}
                            maxLength={PORTFOLIO_THEME_MAX_LENGTH}
                            onChange={(e) =>
                              updatePhotoSetting(photo.photoNo, "subTheme", e.target.value)
                            }
                            className={inputClass}
                          />
                          <textarea
                            aria-label={`${photo.label}の説明`}
                            placeholder="説明"
                            value={photo.settings.description}
                            maxLength={PORTFOLIO_DESCRIPTION_MAX_LENGTH}
                            rows={2}
                            onChange={(e) =>
                              updatePhotoSetting(photo.photoNo, "description", e.target.value)
                            }
                            className={inputClass}
                          />
                        </>
                      )}
                    </div>
                    <div className="flex flex-col gap-1">
                      <button
                        type="button"
                        aria-label={`${photo.label}を上へ移動`}
                        disabled={index === 0}
                        onClick={() => movePhoto(index, -1)}
                        className="px-2 py-1 text-sm border rounded disabled:opacity-40"
                      >
                        ↑
                      </button>
                      <button
                        type="button"
                        aria-label={`${photo.label}を下へ移動`}
                        disabled={index === photos.length - 1}
                        onClick={() => movePhoto(index, 1)}
                        className="px-2 py-1 text-sm border rounded disabled:opacity-40"
                      >
                        ↓
                      </button>
                      <button
                        type="button"
                        aria-label={`${photo.label}を外す`}
                        onClick={() => removePhoto(photo.photoNo)}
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
          {photos.length > 0 && photoActions}
        </section>

        {/*
          ライブリージョンはメッセージと同時にDOMへ挿入すると読み上げられないため常設し、中身だけを差し替える
        */}
        <p role="alert" className="text-red-700 text-sm empty:sr-only">
          {isPublishSettingsError ? "" : submitError}
        </p>

        {/* プレビュー・保存・公開状態の切り替え（中央揃え。プレビューは保存ボタンの左に置く） */}
        <div className="flex flex-col items-center gap-3">
          <div className="flex flex-wrap justify-center gap-3">
            {canPreview && (
              <button
                type="button"
                onClick={() => setShowPreview(true)}
                className="px-6 py-2 border border-blue-700 text-blue-700 rounded hover:bg-blue-50"
              >
                プレビューを表示
              </button>
            )}
            <button
              type="button"
              onClick={handleSave}
              disabled={isSubmitting}
              className="px-6 py-2 bg-blue-700 text-white rounded hover:bg-blue-800 disabled:opacity-50"
            >
              {portfolioNo === undefined ? "下書きとして登録" : "保存する"}
            </button>
            {portfolioNo !== undefined &&
              (statusKbn === "draft" ? (
                <button
                  type="button"
                  onClick={() => handleChangeStatus("published")}
                  disabled={isSubmitting || isDirty}
                  className="px-6 py-2 bg-green-700 text-white rounded hover:bg-green-800 disabled:opacity-50"
                >
                  公開する
                </button>
              ) : (
                <button
                  type="button"
                  onClick={() => handleChangeStatus("draft")}
                  disabled={isSubmitting || isDirty}
                  className="px-6 py-2 bg-gray-600 text-white rounded hover:bg-gray-700 disabled:opacity-50"
                >
                  下書きに戻す
                </button>
              ))}
          </div>
          {/* 公開に必要な設定の不足を表示する間は、未保存の変更の案内をその文言に差し替える */}
          <p role="alert" className="text-sm text-red-700 text-center empty:sr-only">
            {isPublishSettingsError ? submitError : ""}
          </p>
          {portfolioNo !== undefined && isDirty && !isPublishSettingsError && (
            <p className="text-sm text-red-700 text-center">
              公開状態を切り替えるには、先に変更を保存してください
            </p>
          )}
          {/* 公開中だけ、「保存する」「下書きに戻す」の下に公開ページへのリンクを表示する */}
          {portfolioNo !== undefined && statusKbn === "published" && (
            <Link
              href={`/portfolio/${accountId}/${portfolioNo}`}
              target="_blank"
              rel="noopener"
              className="text-blue-700 hover:underline"
            >
              公開ページを見る
            </Link>
          )}
        </div>
      </div>

      {showPicker && (
        <PhotoPickerDialog
          accountId={accountId}
          initialSelected={photos.map(({ photoNo, imageFilePath, label, directionKbn }) => ({
            photoNo,
            imageFilePath,
            label,
            directionKbn,
          }))}
          onComplete={handleCompletePick}
          onCancel={() => setShowPicker(false)}
        />
      )}

      {showPreview && (
        <ModalDialog
          onClose={() => setShowPreview(false)}
          labelledBy="grid-preview-heading"
          initialFocusSelector="[data-dialog-initial-focus]"
          testId="grid-preview-dialog"
          overlayClassName="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4"
          containerClassName="bg-white rounded shadow-lg w-full max-w-[900px] max-h-[90vh] flex flex-col"
        >
          <div className="flex justify-between items-center px-6 py-4 border-b border-gray-200">
            <h2 id="grid-preview-heading" className="font-bold">
              プレビュー
            </h2>
            <button
              type="button"
              data-dialog-initial-focus
              onClick={() => setShowPreview(false)}
              className="px-4 py-2 text-sm border rounded"
            >
              閉じる
            </button>
          </div>
          {/* 写真・行が多いと縦に長くなるため、ダイアログの中だけをスクロールさせる。
              中にフォーカスできる要素がないため、キーボードでもスクロールできるようにする */}
          <div className="overflow-y-auto px-6 py-4" tabIndex={0} aria-label="プレビューの内容">

            {templateKbn === "grid" ? (
              <GridPreview photos={photos} rows={gridRows} />
            ) : templateKbn === "album" ? (
              <AlbumPreview album={album} photos={photos} theme={theme} description={description} />
            ) : templateKbn === "frame" && frameDefinition !== null ? (
              <FramePreview
                definition={frameDefinition}
                photos={photos}
                messages={frameMessages}
                className="w-full px-4 py-4"
              />
            ) : (
              <FeaturePreview photos={photos} />
            )}
          </div>
        </ModalDialog>
      )}

      {successMessage && (
        <ModalDialog
          testId="portfolio-result-dialog"
          label="ポートフォリオの保存結果"
          initialFocusSelector="[data-dialog-initial-focus]"
          onClose={() => setSuccessMessage("")}
          overlayClassName="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4"
          containerClassName="bg-white rounded shadow-lg p-6 w-full max-w-[400px]"
        >
          <p className="mb-4 text-center">{successMessage}</p>
          <div className="flex justify-center">
            <button
              type="button"
              data-dialog-initial-focus
              onClick={() => setSuccessMessage("")}
              className="px-6 py-2 bg-blue-700 text-white rounded hover:bg-blue-800"
            >
              閉じる
            </button>
          </div>
        </ModalDialog>
      )}

      {showDeleteConfirm && (
        <ModalDialog
          onClose={isSubmitting ? undefined : () => setShowDeleteConfirm(false)}
          label="ポートフォリオの削除確認"
          initialFocusSelector="[data-dialog-initial-focus]"
          overlayClassName="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4"
          containerClassName="bg-white rounded shadow-lg p-6 w-full max-w-[400px]"
        >
          <p className="mb-2">ポートフォリオを削除してもよろしいですか？</p>
          <p className="mb-4 text-sm text-red-700">削除したポートフォリオは復元できません。</p>
          <p role="alert" className="text-red-700 text-sm mb-2 empty:sr-only">
            {deleteError}
          </p>
          <div className="flex justify-end gap-3">
            <button
              type="button"
              data-dialog-initial-focus
              onClick={() => setShowDeleteConfirm(false)}
              disabled={isSubmitting}
              className="px-4 py-2 border rounded disabled:opacity-50"
            >
              キャンセル
            </button>
            <button
              type="button"
              onClick={handleDelete}
              disabled={isSubmitting}
              className="px-4 py-2 bg-red-700 text-white rounded hover:bg-red-800 disabled:opacity-50"
            >
              {isSubmitting ? "削除中..." : "削除する"}
            </button>
          </div>
        </ModalDialog>
      )}
    </div>
  );
}

"use client";

import { useEffect, useRef, useState } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useAuth } from "@/lib/auth/AuthProvider";
import {
  getLocationList,
  getPhotoDetail,
  getPhotoUpperLimit,
  registPhotos,
  savePhoto,
  type LocationItem,
  type PhotoDetailResponse,
  type RevertedPortfolioItem,
} from "@/lib/api/client";
import { loginUrlWithRedirect, sanitizeImageUrl } from "@/lib/url";
import {
  LOCATION_ADDRESS_MAX_LENGTH,
  LOCATION_NAME_MAX_LENGTH,
  PHOTO_CAPTION_MAX_LENGTH,
  PHOTO_TAG_MAX_SIZE,
  PHOTO_TITLE_MAX_LENGTH,
  TAG_NAME_MAX_LENGTH,
} from "@/lib/validation";
import { ModalDialog } from "@/components/ui/ModalDialog";
import { LocationMapPicker } from "./LocationMapPicker";

interface TagEntry {
  /** 一覧の React key 兼、既存タグの場合はバックエンドのタグ番号 */
  tagNo: number;
  /** この画面で新規追加されたタグ（サーバー未登録）かどうか */
  isNew: boolean;
  tagJapaneseName: string;
  tagEnglishName: string;
}

/** アップロード可能な画像ファイルの最大サイズ（5MB） */
const MAX_IMAGE_FILE_SIZE = 5 * 1024 * 1024;

/** 撮影場所の入力方法 */
type LocationMode = "none" | "existing" | "new";

/** 新規一括登録で1回に選択できる写真の最大枚数（バックエンドのConsts.PHOTO_BULK_REGIST_MAX_SIZEと合わせる） */
const MAX_BULK_REGIST_SIZE = 10;

/** 項目別エラーのキー（画像ファイルの未選択） */
const IMAGE_ERROR_KEY = "image";

/** 項目別エラーのキー（タイトル（日本語）の未入力） */
const JAPANESE_TITLE_ERROR_KEY = "photoJapaneseTitle";

/** 項目別エラーのキー（タグの日本語名の未入力。タグごとに保持する） */
const tagJapaneseErrorKey = (tagNo: number) => `tag-japanese-${tagNo}`;

/** 入力欄の枠線クラス（項目別エラーがある場合は赤枠にする） */
const fieldBorderClass = (hasError: boolean) =>
  hasError ? "border-red-500" : "border-gray-600";

/**
 * 入力文字列を有限数へ変換する
 *
 * 入力途中の値（空文字・`-`・`1e` 等）は `Number()` で NaN になり、そのまま Leaflet へ渡すと
 * `Invalid LatLng object` で例外になるため、有限数でなければ null を返す
 *
 * @param value 入力欄の文字列
 * @returns 有限数、変換できなければ null
 */
function toFiniteOrNull(value: string): number | null {
  if (!value) return null;
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : null;
}

interface PhotoSettingFormProps {
  photoAccountId: string;
  accountNo?: number;
  photoNo?: number;
}

/**
 * 写真設定フォームコンポーネント
 */
export function PhotoSettingForm({
  photoAccountId,
  accountNo,
  photoNo,
}: PhotoSettingFormProps) {
  const router = useRouter();
  const { isAuthenticated, isLoading: authLoading, user } = useAuth();
  const [savedPhotoNo, setSavedPhotoNo] = useState<number | undefined>(photoNo);
  const isEditMode = savedPhotoNo !== undefined;
  // 既存データの読み込みは accountNo / photoNo の両方が URL から渡された場合のみ行う
  const shouldLoadExisting = accountNo !== undefined && photoNo !== undefined;

  const fileInputRef = useRef<HTMLInputElement>(null);

  // フォーム状態
  // 新規登録時のみ使用（複数ファイル対応）。編集時は既存画像1枚のプレビューのみのため imagePreview を使う
  const [imageFiles, setImageFiles] = useState<File[]>([]);
  const [imagePreviews, setImagePreviews] = useState<string[]>([]);
  const [imagePreview, setImagePreview] = useState<string | null>(null);
  const [existingImageFilePath, setExistingImageFilePath] = useState("");
  // 新規登録時のみ使用。アカウントの残り登録可能枚数（null=無制限、undefined=未取得）
  const [remainingCount, setRemainingCount] = useState<number | null | undefined>(undefined);
  const [photoJapaneseTitle, setPhotoJapaneseTitle] = useState("");
  const [photoEnglishTitle, setPhotoEnglishTitle] = useState("");
  const [caption, setCaption] = useState("");
  const [photoAt, setPhotoAt] = useState("");
  const [directionKbn, setDirectionKbn] = useState("horizontal");
  const [focalLength, setFocalLength] = useState("");
  const [fValue, setFValue] = useState("");
  const [shutterSpeed, setShutterSpeed] = useState("");
  const [iso, setIso] = useState("");
  // 位置情報公開フラグ。新規登録時は安全側に倒して「公開しない」を既定とする
  const [isLocationPublic, setIsLocationPublic] = useState(false);
  // 撮影場所（任意）。「設定しない」を既定とする
  const [locationMode, setLocationMode] = useState<LocationMode>("none");
  const [locationList, setLocationList] = useState<LocationItem[]>([]);
  const [selectedLocationNo, setSelectedLocationNo] = useState<number | "">("");
  const [newManagementName, setNewManagementName] = useState("");
  const [newDisplayName, setNewDisplayName] = useState("");
  const [newAddress, setNewAddress] = useState("");
  const [newLatitude, setNewLatitude] = useState("");
  const [newLongitude, setNewLongitude] = useState("");
  const [tags, setTags] = useState<TagEntry[]>([]);
  const [nextTagNo, setNextTagNo] = useState(1);

  // UI状態
  const [isDataLoading, setIsDataLoading] = useState(shouldLoadExisting);
  const [isSaving, setIsSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [validationErrors, setValidationErrors] = useState<string[]>([]);
  // 必須項目の未入力など、ページ上部ではなく該当入力欄の直下に表示するエラー
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [showSuccessModal, setShowSuccessModal] = useState(false);
  const [successMessage, setSuccessMessage] = useState("写真を保存しました");
  // 写真の更新（撮影場所の削除・位置情報の非公開化）に伴い、公開から下書きに戻した地図型のポートフォリオ
  const [revertedPortfolios, setRevertedPortfolios] = useState<RevertedPortfolioItem[]>([]);
  // 新規一括登録の成功時のみtrue。成功モーダルを閉じたら一覧へ戻る
  const [isBulkRegistSucceeded, setIsBulkRegistSucceeded] = useState(false);
  // 読み込んだ写真の所有者がログインユーザーでない場合（細工 URL 等）
  const [isForbidden, setIsForbidden] = useState(false);

  useEffect(() => {
    if (!authLoading && !isAuthenticated) {
      router.push(loginUrlWithRedirect());
    }
  }, [authLoading, isAuthenticated, router]);

  /**
   * 初期表示（編集モード時に既存データを読み込む）
   */
  useEffect(() => {
    if (authLoading || !isAuthenticated) return;
    if (!shouldLoadExisting || !accountNo || !photoNo) return;

    let cancelled = false;
    const load = async () => {
      try {
        const data: PhotoDetailResponse = await getPhotoDetail(
          photoAccountId,
          photoNo
        );
        if (cancelled) return;
        // URL パス（photoAccountId）は自分でも、クエリで他人の写真番号を
        // 指した細工 URL では他人の写真が返りうる。所有者一致を確認する。
        if (
          user?.accountNo !== undefined &&
          data.accountNo !== user.accountNo
        ) {
          setIsForbidden(true);
          return;
        }
        setPhotoJapaneseTitle(data.photoJapaneseTitle || "");
        setPhotoEnglishTitle(data.photoEnglishTitle || "");
        setCaption(data.caption || "");
        setDirectionKbn(data.directionKbn || "horizontal");
        setFocalLength(data.focalLength != null ? String(data.focalLength) : "");
        setFValue(data.fValue != null ? String(data.fValue) : "");
        setShutterSpeed(
          data.shutterSpeed != null ? String(data.shutterSpeed) : ""
        );
        setIso(data.iso != null ? String(data.iso) : "");
        setIsLocationPublic(data.isLocationPublic ?? false);
        if (data.locationNo) {
          setLocationMode("existing");
          setSelectedLocationNo(data.locationNo);
        }
        setExistingImageFilePath(data.imageFilePath);
        setImagePreview(data.imageFilePath);

        if (data.photoAt) {
          // photoAt は「撮影された壁時計時刻」（バックエンドは LocalDateTime で受け取る）。
          // タイムゾーン変換をせず ISO 文字列の日時部分をそのまま datetime-local へ渡す。
          // （閲覧端末のTZに依存して往復のたびにずれる不具合を防ぐ）
          const match = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}/.exec(data.photoAt);
          if (match) setPhotoAt(match[0]);
        }

        if (data.photoTagList && data.photoTagList.length > 0) {
          const tagEntries = data.photoTagList.map((t) => ({
            tagNo: t.tagNo,
            isNew: false,
            tagJapaneseName: t.tagJapaneseName,
            tagEnglishName: t.tagEnglishName,
          }));
          setTags(tagEntries);
          const maxTagNo = Math.max(...tagEntries.map((t) => t.tagNo));
          setNextTagNo(maxTagNo + 1);
        }
      } catch (err) {
        if (!cancelled) {
          setError(err instanceof Error ? err.message : "エラーが発生しました");
        }
      } finally {
        if (!cancelled) setIsDataLoading(false);
      }
    };

    load();
    return () => {
      cancelled = true;
    };
  }, [authLoading, isAuthenticated, shouldLoadExisting, photoAccountId, accountNo, photoNo, user?.accountNo]);

  /**
   * 新規登録モードのみ、アカウントの残り登録可能枚数を取得する
   *
   * 複数ファイル選択時に、権限上の残り枚数を超える選択をその場で拒否するために使用する。
   * 取得に失敗した場合は無制限扱い（undefinedのまま）とし、最終的な上限判定はバックエンドに委ねる
   */
  useEffect(() => {
    if (authLoading || !isAuthenticated || isEditMode) return;

    let cancelled = false;
    getPhotoUpperLimit(photoAccountId)
      .then((data) => {
        if (!cancelled) setRemainingCount(data.remainingCount);
      })
      .catch(() => {
        // 取得失敗時はフロント側の事前チェックを諦め、バックエンドの最終チェックに委ねる
      });
    return () => {
      cancelled = true;
    };
  }, [authLoading, isAuthenticated, isEditMode, photoAccountId]);

  /**
   * ロケーション一覧の取得（既存ロケーションからの選択肢として使用する）
   *
   * 取得に失敗した場合は空リストのまま（選択肢なし）とし、新規入力での登録は継続して行える
   */
  useEffect(() => {
    if (authLoading || !isAuthenticated) return;

    let cancelled = false;
    getLocationList(photoAccountId)
      .then((data) => {
        if (!cancelled) setLocationList(data.locations);
      })
      .catch(() => {
        // 取得失敗時は選択肢を出さないだけとし、新規入力は妨げない
      });
    return () => {
      cancelled = true;
    };
  }, [authLoading, isAuthenticated, photoAccountId]);

  // 今回選択できる残り枚数（アカウントの残り登録可能枚数と1リクエストの上限枚数のうち小さい方）。
  // remainingCountが未取得（undefined）または無制限（null）の場合は1リクエストの上限のみで制限する
  const maxSelectable =
    remainingCount == null ? MAX_BULK_REGIST_SIZE : Math.min(remainingCount, MAX_BULK_REGIST_SIZE);

  /**
   * 画像選択（新規登録モードのみ。複数選択可）
   *
   * 選択後の合計枚数が残り登録可能枚数・1リクエストの上限枚数を超える場合は、選択自体を拒否する。
   * 画像ファイルは登録後に差し替え・追加できない（バックエンドが更新時はDB上の既存パスを維持する
   * 仕様のため）。編集モードでは呼び出されない
   */
  const handleImageChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const selectedFiles = Array.from(e.target.files ?? []);
    e.target.value = "";
    if (selectedFiles.length === 0) return;

    // accept="image/*" はファイル選択ダイアログの初期フィルタにすぎず、「すべてのファイル」に
    // 切り替えれば任意の形式を選べる。最終判定はバックエンドだが、最大50MBを送ってから
    // 弾かれるのを避けるため選択の時点で確認する
    if (selectedFiles.some((file) => !file.type.startsWith("image/"))) {
      setValidationErrors(["画像ファイルを選択してください"]);
      return;
    }

    if (selectedFiles.some((file) => file.size > MAX_IMAGE_FILE_SIZE)) {
      setValidationErrors(["画像ファイルは5MB以下にしてください"]);
      return;
    }

    if (imageFiles.length + selectedFiles.length > maxSelectable) {
      setValidationErrors([
        `一度に登録できる写真は残り${Math.max(0, maxSelectable - imageFiles.length)}枚までです`,
      ]);
      return;
    }

    setValidationErrors([]);
    clearFieldError(IMAGE_ERROR_KEY);
    setImageFiles([...imageFiles, ...selectedFiles]);
    // プレビューは各ファイルのFileReader完了を待たず、まず選択枚数分のプレースホルダーを
    // 追加して即座に一覧へ反映する（完了順が選択順と一致しない場合があるため、インデックスを
    // 固定して差し替えることで表示順のずれを防ぐ）
    const startIndex = imagePreviews.length;
    setImagePreviews([...imagePreviews, ...selectedFiles.map(() => "")]);
    selectedFiles.forEach((file, i) => {
      const reader = new FileReader();
      reader.onload = () => {
        setImagePreviews((prev) => {
          const next = [...prev];
          next[startIndex + i] = reader.result as string;
          return next;
        });
      };
      reader.readAsDataURL(file);
    });
  };

  /**
   * 項目別エラーを1件取り除く
   *
   * @param key 項目別エラーのキー
   */
  const clearFieldError = (key: string) => {
    setFieldErrors((prev) => {
      if (!(key in prev)) return prev;
      const next = { ...prev };
      delete next[key];
      return next;
    });
  };

  /**
   * 選択済み画像の削除（新規登録モードのみ）
   */
  const handleRemoveImage = (index: number) => {
    setImageFiles(imageFiles.filter((_, i) => i !== index));
    setImagePreviews(imagePreviews.filter((_, i) => i !== index));
  };

  /**
   * タグ追加
   */
  const handleAddTag = () => {
    // バックエンドの `@Size(max = Consts.PHOTO_TAG_MAX_SIZE)` を超える入力は、
    // 最大50MBのアップロードを終えてから400で弾かれるため、追加の時点で止める
    // （上限到達時はボタン自体を非活性にしているため、通常はここに到達しない）
    if (tags.length >= PHOTO_TAG_MAX_SIZE) {
      return;
    }
    setTags([
      ...tags,
      { tagNo: nextTagNo, isNew: true, tagJapaneseName: "", tagEnglishName: "" },
    ]);
    setNextTagNo(nextTagNo + 1);
  };

  /**
   * タグ削除
   */
  const handleRemoveTag = (tagNo: number) => {
    setTags(tags.filter((t) => t.tagNo !== tagNo));
    clearFieldError(tagJapaneseErrorKey(tagNo));
  };

  /**
   * タグ変更
   */
  const handleTagChange = (
    tagNo: number,
    field: "tagJapaneseName" | "tagEnglishName",
    value: string
  ) => {
    setTags(
      tags.map((t) => (t.tagNo === tagNo ? { ...t, [field]: value } : t))
    );
    if (field === "tagJapaneseName") {
      clearFieldError(tagJapaneseErrorKey(tagNo));
    }
  };

  /**
   * バリデーション
   *
   * @returns errors: ページ上部に表示するエラー、fieldErrors: 該当入力欄の直下に表示する項目別エラー
   */
  const validate = (): { errors: string[]; fieldErrors: Record<string, string> } => {
    const errors: string[] = [];
    const newFieldErrors: Record<string, string> = {};
    if (!isEditMode) {
      if (imageFiles.length === 0) {
        newFieldErrors[IMAGE_ERROR_KEY] = "画像ファイルを選択してください";
      }
      if (imageFiles.length > maxSelectable) {
        errors.push(`一度に登録できる写真は${maxSelectable}枚までです`);
      }
      if (imageFiles.some((file) => file.size > MAX_IMAGE_FILE_SIZE)) {
        errors.push("画像ファイルは5MB以下にしてください");
      }
    }
    // backend側は新規登録・更新のいずれも photoJapaneseTitle に @NotBlank を付与しているため、
    // isEditMode を問わず必須にする
    if (!photoJapaneseTitle.trim()) {
      newFieldErrors[JAPANESE_TITLE_ERROR_KEY] = "タイトル（日本語）を入力してください";
    }
    // 文字数はバックエンドの @Size と対応する定数で確認する（送信してから400で弾かれるのを避ける）
    const lengthChecks: { value: string; max: number; label: string }[] = [
      { value: photoJapaneseTitle, max: PHOTO_TITLE_MAX_LENGTH, label: "タイトル（日本語）" },
      { value: photoEnglishTitle, max: PHOTO_TITLE_MAX_LENGTH, label: "タイトル（英語）" },
      { value: caption, max: PHOTO_CAPTION_MAX_LENGTH, label: "キャプション" },
    ];
    for (const { value, max, label } of lengthChecks) {
      if (value.length > max) {
        errors.push(`${label}は${max}文字以内で入力してください`);
      }
    }
    if (photoAt) {
      const photoDate = new Date(photoAt);
      if (photoDate > new Date()) {
        errors.push("撮影日時は過去の日時を指定してください");
      }
    }
    const positiveNumberChecks: { value: string; label: string }[] = [
      { value: focalLength, label: "焦点距離" },
      { value: fValue, label: "F値" },
      { value: shutterSpeed, label: "シャッタースピード" },
      { value: iso, label: "ISO" },
    ];
    for (const { value, label } of positiveNumberChecks) {
      if (!value) continue;
      const num = Number(value);
      if (!Number.isFinite(num) || num <= 0) {
        errors.push(`${label}は正の数値を入力してください`);
      }
    }
    if (tags.length > PHOTO_TAG_MAX_SIZE) {
      errors.push(`タグは${PHOTO_TAG_MAX_SIZE}件までです`);
    }
    // 未入力は該当するタグすべてに項目別エラーを付け、それ以外のチェックは入力済みのタグのみ行う
    for (const tag of tags) {
      if (!tag.tagJapaneseName.trim()) {
        newFieldErrors[tagJapaneseErrorKey(tag.tagNo)] = "タグの日本語名は必須です";
      }
    }
    for (const tag of tags) {
      if (!tag.tagJapaneseName.trim()) continue;
      if (/( |　)/.test(tag.tagJapaneseName)) {
        errors.push("タグの日本語名にスペースは使用できません");
        break;
      }
      if (
        tag.tagJapaneseName.length > TAG_NAME_MAX_LENGTH ||
        tag.tagEnglishName.length > TAG_NAME_MAX_LENGTH
      ) {
        errors.push(`タグ名は${TAG_NAME_MAX_LENGTH}文字以内で入力してください`);
        break;
      }
    }
    if (locationMode === "existing" && selectedLocationNo === "") {
      errors.push("ロケーションを選択してください");
    }
    if (locationMode === "new") {
      if (!newManagementName.trim()) {
        errors.push("管理名を入力してください");
      } else if (newManagementName.length > LOCATION_NAME_MAX_LENGTH) {
        errors.push(`管理名は${LOCATION_NAME_MAX_LENGTH}文字以内で入力してください`);
      }
      if (!newDisplayName.trim()) {
        errors.push("表示名を入力してください");
      } else if (newDisplayName.length > LOCATION_NAME_MAX_LENGTH) {
        errors.push(`表示名は${LOCATION_NAME_MAX_LENGTH}文字以内で入力してください`);
      }
      if (newAddress.length > LOCATION_ADDRESS_MAX_LENGTH) {
        errors.push(`住所は${LOCATION_ADDRESS_MAX_LENGTH}文字以内で入力してください`);
      }
      if (!newLatitude || !newLongitude) {
        errors.push("地図をクリックするか、緯度・経度を入力してください");
      } else {
        // 範囲外・桁数過多の値はDBの列定義（decimal(11,4)）を超えてサーバーエラーになるため、
        // 送信前に弾く（バックエンド側のBean Validationと二重で守る）
        const latitudeValue = Number(newLatitude);
        const longitudeValue = Number(newLongitude);
        if (!Number.isFinite(latitudeValue) || latitudeValue < -90 || latitudeValue > 90) {
          errors.push("緯度は -90 から 90 の範囲で入力してください");
        }
        if (!Number.isFinite(longitudeValue) || longitudeValue < -180 || longitudeValue > 180) {
          errors.push("経度は -180 から 180 の範囲で入力してください");
        }
      }
    }
    return { errors, fieldErrors: newFieldErrors };
  };

  /**
   * 登録する
   */
  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (isSaving) return;
    // 送信中のセッション失効に備えた防御的チェック（通常はガードで弾かれる）
    if (!user) {
      setError("セッションが切れました。お手数ですが再度ログインしてください");
      return;
    }
    const { errors, fieldErrors: newFieldErrors } = validate();
    if (errors.length > 0 || Object.keys(newFieldErrors).length > 0) {
      setValidationErrors(errors);
      setFieldErrors(newFieldErrors);
      return;
    }
    setValidationErrors([]);
    setFieldErrors({});
    setIsSaving(true);
    setError(null);

    try {
      const formData = new FormData();

      if (isEditMode && savedPhotoNo) {
        formData.append("photoNo", String(savedPhotoNo));
      }
      if (isEditMode) {
        // 向き区分は更新時のみ送信する（新規登録時はバックエンドが画像の実際のピクセルサイズから判定するため、
        // 複数枚の向きが混在してもクライアントの単一選択と食い違わない）
        formData.append("directionKbn", directionKbn);
        if (existingImageFilePath) {
          formData.append("imageFilePath", existingImageFilePath);
        }
      } else {
        // 新規一括登録：複数ファイルを同じフィールド名で送信する（共通のタイトル〜タグは1セットのみ）
        imageFiles.forEach((file) => formData.append("imageFiles", file));
      }
      if (photoJapaneseTitle) {
        formData.append("photoJapaneseTitle", photoJapaneseTitle);
      }
      if (photoEnglishTitle) {
        formData.append("photoEnglishTitle", photoEnglishTitle);
      }
      if (caption) {
        formData.append("caption", caption);
      }
      if (photoAt) {
        formData.append("photoAt", photoAt);
      }
      if (focalLength) {
        formData.append("focalLength", focalLength);
      }
      if (fValue) {
        formData.append("fValue", fValue);
      }
      if (shutterSpeed) {
        formData.append("shutterSpeed", shutterSpeed);
      }
      if (iso) {
        formData.append("iso", iso);
      }
      formData.append("isLocationPublic", String(isLocationPublic));

      if (locationMode === "existing" && selectedLocationNo !== "") {
        formData.append("locationNo", String(selectedLocationNo));
      } else if (locationMode === "new") {
        formData.append("managementName", newManagementName);
        formData.append("displayName", newDisplayName);
        if (newAddress) {
          formData.append("address", newAddress);
        }
        formData.append("latitude", newLatitude);
        formData.append("longitude", newLongitude);
      }

      tags.forEach((tag, index) => {
        formData.append(
          `photoTagRegistRequestList[${index}].accountNo`,
          String(user.accountNo)
        );
        if (isEditMode && savedPhotoNo) {
          formData.append(
            `photoTagRegistRequestList[${index}].photoNo`,
            String(savedPhotoNo)
          );
        }
        // 新規タグはクライアント採番値を送らない（バックエンドは保存時に
        // タグ番号を 1..N へ振り直すため、既存レコードの主キーと解釈されうる
        // 値を送るのを避ける）。既存タグは実タグ番号をそのまま送る。
        if (!tag.isNew) {
          formData.append(
            `photoTagRegistRequestList[${index}].tagNo`,
            String(tag.tagNo)
          );
        }
        formData.append(
          `photoTagRegistRequestList[${index}].tagJapaneseName`,
          tag.tagJapaneseName
        );
        formData.append(
          `photoTagRegistRequestList[${index}].tagEnglishName`,
          tag.tagEnglishName || ""
        );
      });

      if (isEditMode) {
        const result = await savePhoto(photoAccountId, formData);
        setSavedPhotoNo(result.photoNo);
        setExistingImageFilePath(result.imageFilePath);
        const reverted = result.revertedPortfolioList ?? [];
        setRevertedPortfolios(reverted);
        // 下書きに戻したポートフォリオがある場合は、撮影場所を確認して公開し直すよう促すサーバーのメッセージを表示する
        setSuccessMessage(reverted.length > 0 ? result.message : "写真を保存しました");
        setIsBulkRegistSucceeded(false);
      } else {
        const result = await registPhotos(photoAccountId, formData);
        setRevertedPortfolios([]);
        setSuccessMessage(`${result.registeredCount}枚の写真を保存しました`);
        setIsBulkRegistSucceeded(true);
      }
      setShowSuccessModal(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : "エラーが発生しました");
    } finally {
      setIsSaving(false);
    }
  };

  /**
   * 成功モーダルを閉じる
   *
   * 新規一括登録の直後は、このフォームで続けて編集できる対象が存在しないため一覧へ戻る。
   * 更新の場合は同じ写真の編集を続けられるよう、モーダルを閉じるだけに留める
   */
  const handleCloseSuccessModal = () => {
    setShowSuccessModal(false);
    if (isBulkRegistSucceeded) {
      router.push(`/photo/${photoAccountId}/photo_list`);
    }
  };

  if (authLoading || isDataLoading) {
    return (
      <div className="min-h-screen bg-black text-white flex justify-center items-center">
        <p className="text-gray-400">読み込み中...</p>
      </div>
    );
  }

  if (!isAuthenticated) {
    return null;
  }

  if (user?.accountId !== photoAccountId || isForbidden) {
    return (
      <div className="min-h-screen bg-black text-white flex justify-center items-center">
        <p className="text-red-500">この操作を行う権限がありません</p>
      </div>
    );
  }

  // 編集モードの既存写真プレビュー用 src（サニタイズ済み URL）。
  // サニタイズで空になる（＝許可されない URL）場合は null にしてプレビューを出さない。
  const previewSrc = sanitizeImageUrl(imagePreview) || null;
  const remainingSelectable = Math.max(0, maxSelectable - imageFiles.length);

  return (
    <div className="min-h-screen bg-black text-white pb-10">
      <header>
        <Link
          href={`/photo/${photoAccountId}/photo_list`}
          className="fixed top-[5px] left-[10px] text-xl text-gray-400 z-[1000] no-underline"
        >
          &larr; back
        </Link>
      </header>
      <div className="max-w-2xl mx-auto px-4 pt-8">
        <h1 className="text-xl font-bold mb-6 text-center">
          {isEditMode ? "写真編集" : "写真登録"}
        </h1>

        {error && (
          <div className="mb-4 p-3 border border-red-500 text-red-500" role="alert">
            {error}
          </div>
        )}

        {validationErrors.length > 0 && (
          <div
            className="mb-4 p-3 border border-red-500 text-red-500"
            data-testid="validation-errors"
            role="alert"
          >
            {validationErrors.map((err, i) => (
              <p key={i}>{err}</p>
            ))}
          </div>
        )}

        <form onSubmit={handleSubmit}>
          {/* 画像アップロード */}
          <div className="mb-4">
            {/* 新規登録時のファイル入力は視覚的に隠した <input> なので、対応コントロールを
                包まない <label> は使わず、グループの見出しとして表示する */}
            <p className="block text-sm text-gray-400 mb-1">
              画像ファイル{!isEditMode && " *"}
            </p>
            {isEditMode ? (
              // 画像ファイルは登録後は差し替え不可（バックエンド仕様）。編集モードでは
              // 選択操作自体をUI上から無くし、既存画像のプレビュー表示のみを行う
              previewSrc && (
                <div className="mt-2 flex flex-col items-center">
                  <img
                    src={previewSrc}
                    alt="プレビュー"
                    className="max-w-full max-h-[300px]"
                    style={{ objectFit: "contain" }}
                    data-testid="image-preview"
                  />
                  <p className="text-sm text-gray-400 mt-1">
                    画像ファイルは登録後に変更できません
                  </p>
                </div>
              )
            ) : (
              <>
                {/* 新規登録時のみ複数ファイルを選択できる。写真ごとに個別のメタデータは
                    設定できず、タイトル〜タグは選択した全ての写真に共通で登録される */}
                <input
                  ref={fileInputRef}
                  type="file"
                  accept="image/*"
                  multiple
                  onChange={handleImageChange}
                  className="hidden"
                  aria-label="画像ファイル"
                  data-testid="image-input"
                />
                {imagePreviews.length > 0 && (
                  <div className="grid grid-cols-3 gap-2 mt-2 mb-2">
                    {imagePreviews.map((src, index) => (
                      <div
                        key={index}
                        className="relative min-h-24 bg-gray-800"
                        data-testid={`image-preview-item-${index}`}
                      >
                        {src && (
                          <img
                            src={src}
                            alt={`プレビュー${index + 1}`}
                            className="w-full h-24 object-cover border border-gray-600"
                            data-testid={`image-preview-${index}`}
                          />
                        )}
                        <button
                          type="button"
                          onClick={() => handleRemoveImage(index)}
                          className="absolute top-0 right-0 bg-red-600 text-white w-5 h-5 leading-none border-none cursor-pointer hover:bg-red-700"
                          aria-label={`${index + 1}枚目の画像を削除`}
                          data-testid={`remove-image-${index}`}
                        >
                          ×
                        </button>
                      </div>
                    ))}
                  </div>
                )}
                {remainingSelectable > 0 ? (
                  <button
                    type="button"
                    onClick={() => fileInputRef.current?.click()}
                    aria-describedby={
                      fieldErrors[IMAGE_ERROR_KEY] ? "image-file-error" : undefined
                    }
                    className="bg-gray-700 text-white px-4 py-2 border border-gray-600 cursor-pointer hover:bg-gray-600"
                  >
                    {imageFiles.length > 0 ? "＋ファイルを追加" : "ファイルを選択"}
                  </button>
                ) : (
                  <p className="text-sm text-gray-400">
                    登録枚数の上限に達しているため、これ以上写真を追加できません
                  </p>
                )}
                {remainingCount !== null && remainingCount !== undefined && (
                  <p className="text-xs text-gray-400 mt-1">
                    今回はあと{remainingSelectable}枚まで選択できます（アカウントの残り登録可能枚数:
                    {remainingCount}枚）
                  </p>
                )}
                {fieldErrors[IMAGE_ERROR_KEY] && (
                  <p
                    id="image-file-error"
                    className="text-red-500 text-sm mt-1"
                    data-testid="image-file-error"
                  >
                    {fieldErrors[IMAGE_ERROR_KEY]}
                  </p>
                )}
              </>
            )}
          </div>

          {/* タイトル（日本語） */}
          <div className="mb-4">
            <label htmlFor="photo-japanese-title" className="block text-sm text-gray-400 mb-1">
              タイトル（日本語） *
            </label>
            <input
              id="photo-japanese-title"
              type="text"
              value={photoJapaneseTitle}
              onChange={(e) => {
                setPhotoJapaneseTitle(e.target.value);
                clearFieldError(JAPANESE_TITLE_ERROR_KEY);
              }}
              maxLength={PHOTO_TITLE_MAX_LENGTH}
              aria-required="true"
              aria-invalid={!!fieldErrors[JAPANESE_TITLE_ERROR_KEY]}
              aria-describedby={
                fieldErrors[JAPANESE_TITLE_ERROR_KEY] ? "photo-japanese-title-error" : undefined
              }
              className={`w-full bg-gray-800 text-white border ${fieldBorderClass(
                !!fieldErrors[JAPANESE_TITLE_ERROR_KEY]
              )} p-2`}
              data-testid="japanese-title-input"
            />
            {fieldErrors[JAPANESE_TITLE_ERROR_KEY] && (
              <p
                id="photo-japanese-title-error"
                className="text-red-500 text-sm mt-1"
                data-testid="japanese-title-error"
              >
                {fieldErrors[JAPANESE_TITLE_ERROR_KEY]}
              </p>
            )}
          </div>

          {/* タイトル（英語） */}
          <div className="mb-4">
            <label htmlFor="photo-english-title" className="block text-sm text-gray-400 mb-1">
              タイトル（英語）
            </label>
            <input
              id="photo-english-title"
              type="text"
              value={photoEnglishTitle}
              onChange={(e) => setPhotoEnglishTitle(e.target.value)}
              maxLength={PHOTO_TITLE_MAX_LENGTH}
              className="w-full bg-gray-800 text-white border border-gray-600 p-2"
              data-testid="english-title-input"
            />
          </div>

          {/* 撮影日時 */}
          <div className="mb-4">
            <label htmlFor="photo-at" className="block text-sm text-gray-400 mb-1">
              撮影日時
            </label>
            <input
              id="photo-at"
              type="datetime-local"
              value={photoAt}
              onChange={(e) => setPhotoAt(e.target.value)}
              className="w-full bg-gray-800 text-white border border-gray-600 p-2"
              data-testid="photo-at-input"
            />
          </div>

          {/* 向き（編集時のみ。新規登録時はバックエンドが画像の実際のピクセルサイズから判定するため選択不要） */}
          {isEditMode && (
            <div className="mb-4">
              <label htmlFor="photo-direction" className="block text-sm text-gray-400 mb-1">向き *</label>
              <select
                id="photo-direction"
                value={directionKbn}
                onChange={(e) => setDirectionKbn(e.target.value)}
                className="w-full bg-gray-800 text-white border border-gray-600 p-2"
                data-testid="direction-select"
              >
                <option value="horizontal">横</option>
                <option value="vertical">縦</option>
              </select>
            </div>
          )}

          {/* EXIF情報 */}
          {!isEditMode && (
            <p className="text-xs text-gray-400 mb-2">
              画像ファイルに焦点距離、F値、シャッタースピード、ISOの情報があれば自動登録されます
            </p>
          )}
          <div className="grid grid-cols-2 gap-4 mb-4">
            <div>
              <label htmlFor="photo-focal-length" className="block text-sm text-gray-400 mb-1">
                焦点距離 (mm)
              </label>
              <input
                id="photo-focal-length"
                type="number"
                value={focalLength}
                onChange={(e) => setFocalLength(e.target.value)}
                className="w-full bg-gray-800 text-white border border-gray-600 p-2"
                data-testid="focal-length-input"
              />
            </div>
            <div>
              <label htmlFor="photo-f-value" className="block text-sm text-gray-400 mb-1">F値</label>
              <input
                id="photo-f-value"
                type="number"
                step="0.1"
                value={fValue}
                onChange={(e) => setFValue(e.target.value)}
                className="w-full bg-gray-800 text-white border border-gray-600 p-2"
                data-testid="f-value-input"
              />
            </div>
            <div>
              <label htmlFor="photo-shutter-speed" className="block text-sm text-gray-400 mb-1">
                シャッタースピード (秒)
              </label>
              <input
                id="photo-shutter-speed"
                type="number"
                step="0.0001"
                value={shutterSpeed}
                onChange={(e) => setShutterSpeed(e.target.value)}
                className="w-full bg-gray-800 text-white border border-gray-600 p-2"
                data-testid="shutter-speed-input"
              />
            </div>
            <div>
              <label htmlFor="photo-iso" className="block text-sm text-gray-400 mb-1">ISO</label>
              <input
                id="photo-iso"
                type="number"
                value={iso}
                onChange={(e) => setIso(e.target.value)}
                className="w-full bg-gray-800 text-white border border-gray-600 p-2"
                data-testid="iso-input"
              />
            </div>
          </div>

          {/* 撮影場所 */}
          <fieldset className="mb-4">
            <legend className="text-sm text-gray-400 mb-2">撮影場所</legend>
            <div className="flex gap-4 mb-2 text-sm">
              <label className="flex items-center gap-1">
                <input
                  type="radio"
                  name="locationMode"
                  checked={locationMode === "none"}
                  onChange={() => setLocationMode("none")}
                  data-testid="location-mode-none"
                />
                設定しない
              </label>
              <label className="flex items-center gap-1">
                <input
                  type="radio"
                  name="locationMode"
                  checked={locationMode === "existing"}
                  onChange={() => setLocationMode("existing")}
                  data-testid="location-mode-existing"
                />
                既存のロケーションから選択
              </label>
              <label className="flex items-center gap-1">
                <input
                  type="radio"
                  name="locationMode"
                  checked={locationMode === "new"}
                  onChange={() => setLocationMode("new")}
                  data-testid="location-mode-new"
                />
                新規登録
              </label>
            </div>

            {locationMode === "existing" && (
              <select
                value={selectedLocationNo}
                onChange={(e) =>
                  setSelectedLocationNo(e.target.value ? Number(e.target.value) : "")
                }
                aria-label="登録済みのロケーション"
                className="w-full bg-gray-800 text-white border border-gray-600 p-2"
                data-testid="location-select"
              >
                <option value="">選択してください</option>
                {locationList.map((location) => (
                  <option key={location.locationNo} value={location.locationNo}>
                    {location.managementName}
                    {location.address ? `（${location.address}）` : ""}
                  </option>
                ))}
              </select>
            )}

            {locationMode === "new" && (
              <div className="flex flex-col gap-2">
                {/* 可視ラベルを持たせる（placeholderは入力開始で消えるためラベル代わりにしない） */}
                <label
                  htmlFor="new-location-management-name"
                  className="block text-sm text-gray-400"
                >
                  管理名 *
                </label>
                <input
                  id="new-location-management-name"
                  type="text"
                  value={newManagementName}
                  onChange={(e) => setNewManagementName(e.target.value)}
                  maxLength={LOCATION_NAME_MAX_LENGTH}
                  aria-required="true"
                  aria-describedby="new-location-management-name-help"
                  className="w-full bg-gray-800 text-white border border-gray-600 p-2"
                  data-testid="new-location-management-name-input"
                />
                <p id="new-location-management-name-help" className="text-xs text-gray-400">
                  管理名は自分がロケーションを識別するための名称です（他のユーザーには表示されません）。
                </p>
                <label htmlFor="new-location-display-name" className="block text-sm text-gray-400">
                  表示名 *
                </label>
                <input
                  id="new-location-display-name"
                  type="text"
                  value={newDisplayName}
                  onChange={(e) => setNewDisplayName(e.target.value)}
                  maxLength={LOCATION_NAME_MAX_LENGTH}
                  aria-required="true"
                  aria-describedby="new-location-display-name-help"
                  className="w-full bg-gray-800 text-white border border-gray-600 p-2"
                  data-testid="new-location-display-name-input"
                />
                <p id="new-location-display-name-help" className="text-xs text-gray-400">
                  表示名は写真詳細ページで表示される名称です。
                </p>
                <p id="location-map-picker-help" className="text-xs text-gray-400">
                  地図をクリックすると緯度・経度が自動入力されます。キーボード操作の場合や、うまく取得できない場合は、下の緯度・経度を直接入力してください。
                  住所の自動取得のため、クリックした地点の緯度・経度を OpenStreetMap
                  （Nominatim）へ送信します。
                </p>
                {/* onAddressResolved で住所だけを反映する。座標を再設定すると、逆ジオコーディングの
                    通信中に緯度・経度を手入力していた場合にクリック位置へ巻き戻してしまう */}
                <LocationMapPicker
                  latitude={toFiniteOrNull(newLatitude)}
                  longitude={toFiniteOrNull(newLongitude)}
                  describedById="location-map-picker-help"
                  onPick={(lat, lng) => {
                    setNewLatitude(String(lat));
                    setNewLongitude(String(lng));
                  }}
                  onAddressResolved={(address) => setNewAddress(address)}
                />
                <div className="grid grid-cols-2 gap-2">
                  <div>
                    <label
                      htmlFor="new-location-latitude"
                      className="block text-sm text-gray-400 mb-1"
                    >
                      緯度 *
                    </label>
                    <input
                      id="new-location-latitude"
                      type="number"
                      step="0.0001"
                      min={-90}
                      max={90}
                      value={newLatitude}
                      onChange={(e) => setNewLatitude(e.target.value)}
                      aria-required="true"
                      className="w-full bg-gray-800 text-white border border-gray-600 p-2"
                      data-testid="new-location-latitude-input"
                    />
                  </div>
                  <div>
                    <label
                      htmlFor="new-location-longitude"
                      className="block text-sm text-gray-400 mb-1"
                    >
                      経度 *
                    </label>
                    <input
                      id="new-location-longitude"
                      type="number"
                      step="0.0001"
                      min={-180}
                      max={180}
                      value={newLongitude}
                      onChange={(e) => setNewLongitude(e.target.value)}
                      aria-required="true"
                      className="w-full bg-gray-800 text-white border border-gray-600 p-2"
                      data-testid="new-location-longitude-input"
                    />
                  </div>
                </div>
                <label htmlFor="new-location-address" className="block text-sm text-gray-400">
                  住所（任意）
                </label>
                <input
                  id="new-location-address"
                  type="text"
                  value={newAddress}
                  maxLength={LOCATION_ADDRESS_MAX_LENGTH}
                  onChange={(e) => setNewAddress(e.target.value)}
                  className="w-full bg-gray-800 text-white border border-gray-600 p-2"
                  data-testid="new-location-address-input"
                />
              </div>
            )}
          </fieldset>

          {/* 位置情報の公開設定 */}
          <div className="mb-4">
            <label className="flex items-center gap-2 text-sm text-gray-400">
              <input
                type="checkbox"
                checked={isLocationPublic}
                onChange={(e) => setIsLocationPublic(e.target.checked)}
                aria-describedby="location-public-help"
                data-testid="location-public-checkbox"
              />
              撮影場所（緯度経度・住所・表示名）を他のユーザーにも公開する
            </label>
            <div id="location-public-help" className="text-xs text-gray-400 mt-1">
              <p>オフの場合、この画面で設定した撮影場所は本人にのみ表示されます。</p>
              {/* この設定はAPIレスポンスの制御のみで、画像ファイルそのものは加工せずに配信される */}
              <p className="mt-1" data-testid="exif-location-notice">
                ただし、画像ファイル自体に埋め込まれた位置情報（EXIFのGPS情報）は除去されません。オフにしても、画像をダウンロードすれば撮影地点を読み取れる場合があります。撮影場所を知られたくない写真は、アップロード前に画像側の位置情報を削除してください。
              </p>
            </div>
          </div>

          {/* キャプション */}
          <div className="mb-4">
            <label htmlFor="photo-caption" className="block text-sm text-gray-400 mb-1">
              キャプション
            </label>
            <textarea
              id="photo-caption"
              value={caption}
              onChange={(e) => setCaption(e.target.value)}
              maxLength={PHOTO_CAPTION_MAX_LENGTH}
              rows={4}
              className="w-full bg-gray-800 text-white border border-gray-600 p-2"
              data-testid="caption-input"
            />
          </div>

          {/* タグ */}
          <fieldset className="mb-6">
            <legend className="text-sm text-gray-400 mb-2">タグ</legend>
            {tags.map((tag, index) => {
              const tagJapaneseError = fieldErrors[tagJapaneseErrorKey(tag.tagNo)];
              return (
                <div key={tag.tagNo} className="mb-2">
                  <div
                    className="flex gap-2"
                    data-testid={`tag-entry-${tag.tagNo}`}
                  >
                    <input
                      type="text"
                      value={tag.tagJapaneseName}
                      onChange={(e) =>
                        handleTagChange(tag.tagNo, "tagJapaneseName", e.target.value)
                      }
                      maxLength={TAG_NAME_MAX_LENGTH}
                      placeholder="タグ名（日本語）*"
                      aria-label={`${index + 1}件目のタグ名（日本語）`}
                      aria-invalid={!!tagJapaneseError}
                      aria-describedby={
                        tagJapaneseError ? `${tagJapaneseErrorKey(tag.tagNo)}-error` : undefined
                      }
                      className={`flex-1 bg-gray-800 text-white border ${fieldBorderClass(
                        !!tagJapaneseError
                      )} p-2`}
                      data-testid={`tag-japanese-${tag.tagNo}`}
                    />
                    <input
                      type="text"
                      value={tag.tagEnglishName}
                      onChange={(e) =>
                        handleTagChange(tag.tagNo, "tagEnglishName", e.target.value)
                      }
                      maxLength={TAG_NAME_MAX_LENGTH}
                      placeholder="タグ名（英語）"
                      aria-label={`${index + 1}件目のタグ名（英語）`}
                      className="flex-1 bg-gray-800 text-white border border-gray-600 p-2"
                      data-testid={`tag-english-${tag.tagNo}`}
                    />
                    <button
                      type="button"
                      onClick={() => handleRemoveTag(tag.tagNo)}
                      className="bg-red-600 text-white px-3 border-none cursor-pointer hover:bg-red-700"
                      aria-label={`${index + 1}件目のタグを削除`}
                      data-testid={`remove-tag-${tag.tagNo}`}
                    >
                      ×
                    </button>
                  </div>
                  {tagJapaneseError && (
                    <p
                      id={`${tagJapaneseErrorKey(tag.tagNo)}-error`}
                      className="text-red-500 text-sm mt-1"
                      data-testid={`tag-japanese-error-${tag.tagNo}`}
                    >
                      {tagJapaneseError}
                    </p>
                  )}
                </div>
              );
            })}
            <div className="flex items-center gap-2 mt-2">
              <button
                type="button"
                onClick={handleAddTag}
                disabled={tags.length >= PHOTO_TAG_MAX_SIZE}
                aria-describedby={
                  tags.length >= PHOTO_TAG_MAX_SIZE ? "tag-limit-message" : undefined
                }
                className="bg-transparent border border-gray-500 text-gray-300 px-3 py-1 text-sm cursor-pointer hover:bg-gray-800 disabled:opacity-50 disabled:cursor-not-allowed disabled:hover:bg-transparent"
                data-testid="add-tag-button"
              >
                + タグを追加
              </button>
              {tags.length >= PHOTO_TAG_MAX_SIZE && (
                <p
                  id="tag-limit-message"
                  className="text-sm text-gray-400"
                  data-testid="tag-limit-message"
                >
                  タグは{PHOTO_TAG_MAX_SIZE}件までです
                </p>
              )}
            </div>
          </fieldset>

          {/* 保存・キャンセルボタン */}
          <div className="flex justify-center gap-4">
            <button
              type="button"
              onClick={() =>
                router.push(`/photo/${photoAccountId}/photo_list`)
              }
              className="bg-gray-600 text-white px-6 py-2 border-none cursor-pointer hover:bg-gray-700"
            >
              キャンセル
            </button>
            <button
              type="submit"
              disabled={isSaving}
              className="bg-blue-600 text-white px-6 py-2 border-none cursor-pointer hover:bg-blue-700 disabled:opacity-50 disabled:cursor-not-allowed"
              data-testid="submit-button"
            >
              {isSaving ? "保存中..." : "保存"}
            </button>
          </div>
        </form>
      </div>

      {/* 成功モーダル */}
      {showSuccessModal && (
        <ModalDialog
          testId="success-modal"
          label="保存完了"
          onClose={handleCloseSuccessModal}
          overlayClassName="fixed inset-0 bg-black/70 flex justify-center items-center z-50"
          containerClassName="bg-gray-900 border border-gray-700 p-6 max-w-sm w-full mx-4 text-center relative"
        >
          <button
            type="button"
            aria-label="閉じる"
            onClick={handleCloseSuccessModal}
            className="absolute top-2 right-3 text-xl text-gray-400 bg-transparent border-none cursor-pointer"
          >
            &times;
          </button>
          <p className="text-white">{successMessage}</p>
          {revertedPortfolios.length > 0 && (
            <ul className="mt-3 list-disc pl-5 text-left" data-testid="reverted-portfolio-list">
              {revertedPortfolios.map((portfolio) => (
                <li key={portfolio.portfolioNo}>
                  <Link
                    href={`/${photoAccountId}/portfolio_setting/edit?portfolioNo=${portfolio.portfolioNo}`}
                    className="text-blue-300 underline"
                  >
                    {portfolio.theme}
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </ModalDialog>
      )}
    </div>
  );
}

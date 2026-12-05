import type { Metadata } from "next";
import { AdminPhotoManagement } from "./AdminPhotoManagement";
import { Header } from "@/components/layout/Header";
import { Footer } from "@/components/layout/Footer";
import { AuthGuard } from "@/lib/auth/AuthGuard";

export const metadata: Metadata = {
  title: "写真管理 - WebGallery",
};

/**
 * 管理者用写真管理ページ
 */
export default function AdminPhotoManagementPage() {
  return (
    <>
      <Header />
      {/* 未ログイン時は他の保護ページと同様に /login へ誘導する（配下は管理者権限の判定に専念する） */}
      <AuthGuard>
        <AdminPhotoManagement />
      </AuthGuard>
      <Footer variant="light" />
    </>
  );
}

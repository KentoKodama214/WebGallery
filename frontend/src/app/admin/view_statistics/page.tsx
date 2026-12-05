import type { Metadata } from "next";
import { AdminViewStatistics } from "./AdminViewStatistics";
import { Header } from "@/components/layout/Header";
import { Footer } from "@/components/layout/Footer";
import { AuthGuard } from "@/lib/auth/AuthGuard";

export const metadata: Metadata = {
  title: "アクセス解析 - WebGallery",
};

/**
 * 管理者用アクセス解析ページ
 */
export default function AdminViewStatisticsPage() {
  return (
    <>
      <Header />
      {/* 未ログイン時は他の保護ページと同様に /login へ誘導する（配下は管理者権限の判定に専念する） */}
      <AuthGuard>
        <AdminViewStatistics />
      </AuthGuard>
      <Footer variant="light" />
    </>
  );
}

# MagicOnline Mod Studio (Android)

## Tải đúng file · Choose your download

| Bạn dùng / Platform | File cần tải / Download |
|---|---|
| **Điện thoại hoặc giả lập Android** | **[MagicOnline-ModStudio-Android-v1.0.10.apk](https://github.com/Du0ngVanBa0/MagicOnline-ModAndroid/releases/download/v1.0.10/MagicOnline-ModStudio-Android-v1.0.10.apk)** — khoảng 151 MB |
| **Máy tính Windows** | **[MagicOnline-SkinKit-v0.12.17.zip](https://github.com/Du0ngVanBa0/MagicOnline-AssetStudio/releases/download/v0.12.17/MagicOnline-SkinKit-v0.12.17.zip)** — bộ PC đầy đủ, khoảng 188 MB |

### Cài trên Android

1. Bấm link **`.apk`** ở trên. Tại [release Android v1.0.10](https://github.com/Du0ngVanBa0/MagicOnline-ModAndroid/releases/tag/v1.0.10), mở **Assets** và chọn đúng `MagicOnline-ModStudio-Android-v1.0.10.apk`.
2. Mở APK vừa tải để cài; nếu Android yêu cầu, cấp quyền cài đặt cho ứng dụng đang mở file.
3. Mở **MagicOnline Mod Studio**, chỉnh skin rồi xuất APK game trong ứng dụng. APK đã xuất nằm tại `Downloads/MagicOnlineMod/`.

Đây là ứng dụng **Studio**; APK game đã mod được tạo bên trong Studio. Khi cập nhật Studio, dùng chức năng cập nhật trong app hoặc cài APK Studio mới lên bản cũ.

**Không cần tải `Source code (zip)` hoặc `Source code (tar.gz)` để sử dụng.** Hai file này dành cho người muốn tự sửa/biên dịch mã nguồn.

### English quick start

Download **`MagicOnline-ModStudio-Android-v1.0.10.apk`**, open it and install the Studio app on your Android phone/emulator. Allow installation from the app opening the file if Android asks. Open Studio, customize your skins, then export your game APK to `Downloads/MagicOnlineMod/`. For Windows, download the **full SkinKit ZIP** linked above instead. The GitHub **Source code** archives are for developers and are not installers.

---

Ứng dụng mod skin, nhạc nền và tra cứu MagicOnline trực tiếp trên điện thoại Android — **không cần máy tính (PC)**, giao diện Material 3 hỗ trợ chế độ **Sáng / Tối** và đồng bộ 1:1 với bản PC & MagicDB Web.

## Tính năng chính
- **Tích hợp sẵn dữ liệu game gốc**: Cài đặt và dùng ngay, hỗ trợ nhập thêm file `.apk` phiên bản mới khi cần.
- **Mod Skin cảm ứng 1:1 (Chuẩn PC Studio)**:
  - Chụm 2 ngón phóng to/thu nhỏ, kéo di chuyển trực tiếp chuẩn `540×750` (Chân dung) và `100×100` (Avatar).
  - **Đường kẻ ranh giới khung thẻ (`y=647`)**: Hiển thị vạch đứt nét kèm tay nắm kéo cắt trực tiếp 4 cạnh, vùng cắt mờ đỏ, nút bật nhanh **Cắt 647**, **Vừa / Đầy / 1:1**, **Lưới căn chỉnh**, và thanh kéo **Ngưỡng tách nền đen (`4–65`)**.
  - Xem trước **1:1 khung sao thật trong game** (`5★`–`8★`) cả Chân dung & Avatar đội hình trước khi lưu.
  - Chọn ảnh từ Thư viện máy hoặc áp dụng 1 chạm từ **Kho Ảnh Mod (257+ skin)**.
- **Mod Nhạc nền (BGM Playlist)**: 4 chế độ phát (Giữ nhạc gốc, 1 bài lặp vô tận, Playlist lần lượt, Playlist ngẫu nhiên), nghe thử MP3, chỉnh âm lượng.
- **Tự bảo vệ Skin (Skin Shield)**: Ngăn hot-update server ghi đè lại các skin/nhạc bạn đã mod.
- **Đóng gói & Ký số APK trực tiếp trên điện thoại**: Xuất file APK chuẩn ký số `v1 + v2 + v3`, lưu tại `Downloads/MagicOnlineMod/` và hỗ trợ bấm cài đặt ngay.
- **Tra cứu Tướng & Ải rơi + Thông báo cập nhật**: Đồng bộ trực tiếp với MagicDB, có chuông thông báo `Đã đọc / Chưa đọc`.
- **Tự động cập nhật (Auto-Update via GitHub Releases)**: Tự kiểm tra bản mới khi mở app, tải và cài nâng cấp trực tiếp từ GitHub.

---

## English Summary
Android companion app for customizing **MagicOnline** skins, background music playlists, and browsing Hero Info & Stage Drops directly on your phone — **no PC required**, with Material 3 **Light / Dark** theme parity.

- **Bundled Clean Game Assets**: Ready immediately after installation, with option to import newer `.apk` builds.
- **1:1 PC-Parity Touch Skin Editor**: Portrait (`540×750`) & Avatar (`100×100`) canvas with pinch-to-zoom, 4-edge crop handles, hero plaque guide line (`y=647` snap & quick toggle), Fit / Fill / 1:1, alignment grid, black-background removal threshold (`4–65`), real in-game `5★`–`8★` frame preview, and 1-tap apply from the 257+ Mod Skin Gallery.
- **BGM Playlist & Skin Shield**: Custom soundtrack playback modes and hot-update overwrite protection.
- **On-Device APK Packaging & Signing**: Builds and v1/v2/v3 signs output APKs directly into `Downloads/MagicOnlineMod/`.
- **GitHub Auto-Update & Live Sync**: Mandatory startup update check, notifications bell with read/unread tracking, and live Hero & Drop lookup.

## Build from Source
Place a clean stock `MagicOnline-v12.apk` at `app/src/main/assets/base_game.apk` (excluded from Git due to GitHub's 100 MB file size limit; prebuilt APKs with bundled stock assets are published on [GitHub Releases](https://github.com/Du0ngVanBa0/MagicOnline-ModAndroid/releases)).

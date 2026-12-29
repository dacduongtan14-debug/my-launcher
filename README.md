# Launcher Minecraft Java của bạn

Lõi là [Amethyst-Android](https://github.com/AngelAuraMC/Amethyst-Android) (LGPL-3.0). Repo này gắn tên, icon, màu của bạn lên đó, rồi nhờ GitHub build ra APK.

## Cần có
- Điện thoại Android (nên là chip 64-bit)
- Termux, cài từ **F-Droid** (bản trên CH Play đã cũ)
- Tài khoản GitHub (miễn phí)
- Tài khoản Microsoft **đã mua** Minecraft Java

## Build lần đầu
1. Tải `my-launcher.zip` về mục Download.
2. Mở Termux, chạy lần lượt:

```
termux-setup-storage
pkg update -y && pkg install -y unzip
cd ~ && unzip -o /sdcard/Download/my-launcher.zip
cd my-launcher && bash push.sh
```

3. Termux hiện một mã. Mở https://github.com/login/device, nhập mã để đăng nhập.
4. Mở link `.../actions`, chờ đến khi có dấu tích xanh.
5. Mở link `.../releases`, tải `launcher.apk` và cài (cho phép cài từ nguồn không xác định).
6. Mở app, đăng nhập Microsoft, chọn phiên bản, bấm **CHƠI**.

## Giao diện và Mod / Shader
Màn hình chính và màn Mod / Shader là giao diện riêng, nằm trong thư mục `overlay/`.

Trên màn hình chính bấm **Mod**, **Shader** hoặc **Tài nguyên**, rồi **+ Nhập file** để chọn file trong máy (chọn được nhiều file một lúc).

- **Mod** (`.jar`): cần bản Fabric hoặc Forge đúng đời Minecraft, tạo bằng ô **Thêm phiên bản**. Nút **Tắt / Bật** để thử mod mà không phải xóa.
- **Shader** (`.zip`): ổn nhất là bản **OptiFine**. Nhập file xong, vào game bật ở Options → Video Settings → Shaders.
- **Gói tài nguyên** (`.zip`): vào game bật ở Options → Resource Packs.
- Lõi gốc không hỗ trợ Sodium, nên Iris (cần Sodium) cũng vậy.
- Các phiên bản dùng chung thư mục thì dùng chung mod. Muốn tách riêng: bấm nút bút chì và đặt "Custom path" khác.
- Giống nút mở thư mục của bản gốc, phần này cần đã đăng nhập tài khoản Microsoft.

Muốn đổi chữ trên màn hình thì sửa `overlay/app_pojavlauncher/src/main/res/values/ml_strings.xml`.

## Tăng FPS
Chọn phiên bản, bấm ô **Tăng FPS** trên màn hình chính, rồi chọn một mức:

- **Cân bằng:** tầm nhìn 8 chunk, hình khoảng 720p.
- **FPS tối đa:** tầm nhìn 5 chunk, hình khoảng 540p, tắt mây và ánh sáng mượt.
- **Trả lại như cũ:** hoàn lại đúng những mục đã đổi. Cài đặt khác giữ nguyên.

Cả hai mức đều tắt VSync, tắt chế độ hãm hiệu năng (sustained performance), tắt bóng thực thể, dùng đồ họa Nhanh và đặt trần 120 FPS. Nút này không bao giờ tăng tầm nhìn hay độ phân giải cao hơn mức bạn đang để. Khi chơi, launcher cũng xin màn hình chạy ở tần số quét cao nhất.

Xem FPS trong game: bấm nút **Menu** → **Gửi mã phím tùy chỉnh** → **F3**.

Lưu ý:
- 120 FPS là mức trần, không chắc máy nào cũng đạt. Màn hình phải 120 Hz mới thấy đủ, và bật shader thì FPS giảm nhiều.
- Máy có thể nóng và tốn pin hơn. Nóng quá rồi giật thì bấm **Trả lại như cũ**.
- Tầm nhìn, VSync... ghi vào phiên bản đang chọn. Độ phân giải và chế độ hãm hiệu năng là của cả launcher.

## Đổi tên, màu, icon
- Sửa cấu hình: `nano launcher.conf`
- Đổi icon (ảnh vuông, từ 512px): `cp /sdcard/Download/icon.png ~/my-launcher/icon.png`
  Ảnh nền trong suốt được giữ trọn; ảnh đặc (không trong suốt) sẽ bị cắt bớt mép.
- Đẩy lên để build lại: `bash push.sh`

Cài đè bản mới là được, không mất thế giới, miễn là giữ nguyên `PACKAGE_ID`.
Đừng gỡ app khi chưa sao lưu: gỡ app có thể mất dữ liệu game.

## Build bị đỏ?
Mở tab Actions, bấm lần chạy, bấm bước có dấu X, rồi kéo xuống cuối. Chụp mục **TÓM TẮT LỖI** (hoặc khoảng 40 dòng cuối) gửi cho mình.

## Ghi chú
- Java 8 có sẵn trong APK. Java 17/21/25 tự tải khi phiên bản game cần.
- Tìm mod trên Modrinth dùng được ngay. CurseForge bị tắt, trừ khi bạn thêm secret `CURSEFORGE_API_KEY` trong phần Settings của repo.
- Máy yếu thì thử bản cũ trước (1.12.2, 1.16.5).
- APK được ký bằng khóa debug công khai của Amethyst, nên chỉ cài file từ trang Releases của chính bạn.
- Chia sẻ APK cho người khác thì để repo công khai và giữ file LICENSE.
- Đây không phải sản phẩm của Mojang hay Microsoft.

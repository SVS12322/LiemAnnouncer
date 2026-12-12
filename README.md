# LiemAnnouncer

Plugin thông báo cho Paper 1.20.4 – 1.21.x: chat tuần tự + BossBar có animation + lịch trình thời gian thực + toggle theo người chơi.

## Y?u c?u

- Paper/Purpur 1.20.4 - 1.21.x
- Java 21


## C?i ??t

1. T?i `LiemAnnouncer-1.0.0.jar` t? m?c **Releases** (ho?c build ? d??i).
2. B? v?o th? m?c `plugins/`.
3. Kh?i ??ng l?i server.
4. Ch?nh `plugins/LiemAnnouncer/config.yml` n?u c?n r?i `/reload confirm`.

## Tính năng

**Chat announcements**
- Chạy tuần tự theo danh sách, mỗi mục có `delay` riêng (giây) rồi chuyển mục kế tiếp, hết danh sách quay vòng.
- Mục không thỏa mãn `schedule` bị **bỏ qua ngay**, không chen vào chu kỳ.
- `can-toggle: true` → người chơi tắt được; `false` → sự kiện, luôn hiển thị.

**BossBar (`bossbar.yml` riêng)**
- Animation nhiều `frames` đổi theo `refresh-interval` (tick).
- `mode: marquee` → chữ chạy ngang trong cửa sổ `width` ký tự.
- `progress: -1` thanh đầy; `0` đếm ngược theo `duration`; `>0` bắt đầu từ tỷ lệ đó.
- `pinned: true` ghim cố định (thắng theo `priority`), `false` tham gia vòng xoay.
- `can-toggle` hoạt động độc lập với chat.

**Schedule (áp dụng cho cả chat và bossbar)**
- `day-of-month: '1-30'` hoặc `'1,15,30'`
- `start` / `end`: `dd/MM/yyyy HH:mm`
- `day-of-week: [SATURDAY, SUNDAY]`
- `time-window: '19:00-22:00'` — hỗ trợ qua nửa đêm `'22:00-02:00'`
- Bỏ trống = chạy mọi lúc. Múi giờ cấu hình trong `config.yml` (`timezone`).

**Màu sắc**
- Legacy `&a`, `&l`, `&#RRGGBB`
- MiniMessage `<red>`, `<gradient:#a:#b>`, `<bold>`
- Trộn cả hai trên cùng một dòng đều chạy đúng.

**PlaceholderAPI** — softdepend, thiếu PAPI vẫn chạy bình thường.

## Lệnh

| Lệnh | Quyền | Mô tả |
|---|---|---|
| `/tb toggle [chat\|bossbar\|all]` | `liemannouncer.toggle` | Bật/tắt thông báo thường |
| `/tb on\|off [chat\|bossbar\|all]` | `liemannouncer.toggle` | Đặt trạng thái rõ ràng |
| `/tb reload` | `liemannouncer.admin` | Nạp lại config + bossbar.yml ngay |
| `/tb send <id>` | `liemannouncer.admin` | Ép hiển thị một thông báo để test |
| `/tb list` | `liemannouncer.admin` | Liệt kê id + lịch trình |
| `/tb status` | `liemannouncer.admin` | Trạng thái engine |

`liemannouncer.bypass` → vẫn thấy thông báo dù đã tắt (dùng để test).

## Lưu trữ

`config.yml` → `settings.storage.type`:
- `YAML` (`players.yml`) — cache RAM, flush mỗi 5 giây
- `SQLITE` (`players.db`) — WAL + busy_timeout, upsert

## Build

```bat
build-jar.bat
```
Hoặc Maven: `mvn package`. Jar ra ở `build/LiemAnnouncer-1.0.0.jar`.

Sửa biến `JAVA` trong `build-jar.bat` nếu JDK 21 nằm chỗ khác.

## Cấu trúc

```
src/main/java/vn/liem/liemannouncer/
  LiemAnnouncerPlugin.java     khởi tạo + reload
  config/AnnouncerConfig.java  đọc config, swap atomic
  schedule/Schedule.java       logic lịch trình
  schedule/ScheduleParser.java config → Schedule
  engine/ScheduleCache.java    tính lịch trên thread phụ (5s/lần)
  engine/ChatEngine.java       chuỗi chat tuần tự
  engine/BossBarEngine.java    animation bossbar
  model/                       record ChatAnnouncement, BossBarAnnouncement
  storage/                     Storage, YamlStorage, SqliteStorage
  hook/Placeholders.java       cầu PlaceholderAPI
  listener/PlayerListener.java join/quit bossbar
  command/ToggleCommand.java   mọi subcommand
  util/Text.java               legacy + MiniMessage + hex
```

## Ghi chú thiết kế

- **Schedule tách khỏi tick**: `ScheduleCache` chạy async 5 giây/lần, main thread chỉ đọc `Set<String>` đã tính sẵn. Không gọi `LocalDateTime.now()` trong lúc tick.
- **Gửi phải đồng bộ**: `sendMessage` / `showBossBar` là Bukkit API — gửi từ async sẽ lỗi "Asynchronous player access". Nên chỉ phần tính lịch là async.
- **Reload an toàn**: config build list cục bộ rồi swap vào field `volatile`, thread async không bao giờ thấy list nửa vời.
- **BossBar theo người chơi**: mỗi player một `BossBar` riêng để toggle độc lập; frame chỉ đổi theo `refresh-interval` của từng bar.

# SoChillTeam

- **Phiên bản:** `1.0.1`
- **Tác giả (Dev):** `MinhTaz`
- **Hỗ trợ máy chủ:** **Folia** (`folia-supported: true`) & **Paper / Spigot** `1.20` – `1.21.x`
- **Java yêu cầu:** `Java 17+`

**SoChillTeam** là plugin quản lý Team viết mới sạch 100%, sử dụng scheduler gốc của Folia (`AsyncScheduler`, `GlobalRegionScheduler`, `EntityScheduler`, `teleportAsync`), lưu trữ SQLite/MySQL qua HikariCP và đồng bộ đầy đủ **13 giao diện GUI** tùy chỉnh theo file YAML.

## Tải xuống nhanh

- **Plugin JAR (v1.0.1):** [SoChillTeam-1.0.1.jar](https://github.com/tazmnc/SoChillTeam/raw/main/releases/SoChillTeam-1.0.1.jar)

---

## Yêu cầu & Cài đặt

### Yêu cầu
- Máy chủ **Paper** hoặc **Folia** phiên bản `1.20` trở lên (`api-version: '1.20'`).
- **Java 17+** (khuyến nghị Java 21 cho Paper/Folia 1.21.x).
- Máy chủ có kết nối mạng lần đầu khởi động để Paper/Folia tự tải `libraries` trong `plugin.yml` (`HikariCP 5.1.0`, `sqlite-jdbc 3.46.0.0`, `mysql-connector-j 8.4.0`).

### Plugin hỗ trợ tùy chọn (`softdepend`)
- **Vault** + plugin kinh tế (EssentialsX Economy, CMI, v.v.): bắt buộc nếu dùng ngân hàng team (`/team bank`), phí tạo team hoặc phí đổi tag.
- **PlaceholderAPI**: để dùng các placeholder `%sochillteam_*%` và `%zelteams_*%`.
- **WorldGuard**, **Essentials**, **DeluxeCombat**: khai báo tương thích thứ tự nạp plugin.

### Cách cài đặt
1. Tải file `SoChillTeam-1.0.1.jar` và bỏ vào thư mục `plugins/` của server.
2. Khởi động lại server để plugin tự sinh toàn bộ cấu hình:
   - `plugins/SoChillTeam/settings.yml`
   - `plugins/SoChillTeam/database.yml`
   - `plugins/SoChillTeam/sounds.yml`
   - `plugins/SoChillTeam/language.yml`
   - `plugins/SoChillTeam/menu/*.yml` (13 file GUI)
3. Chỉnh cấu hình theo nhu cầu và dùng `/teamreload` để nạp lại.

---

## Danh sách 13 giao diện GUI (`menu/*.yml`)

| # | File YAML | Loại / Kích thước | Mô tả tính năng |
|---|---|---|---|
| 1 | `menu/team-gui.yml` | Chest 27 slot | Menu chính; tự chuyển giữa `disposition` (đã có team) và `disposition-alternative` (chưa có team) |
| 2 | `menu/members-gui.yml` | Chest 36 slot | Danh sách thành viên phân trang: leader head, promote (trái), demote (phải), kick xác nhận (shift-click), slot trống mời thành viên |
| 3 | `menu/allies-gui.yml` | Chest 36 slot | Quản lý đồng minh phân trang: chuột phải hủy liên minh (có xác nhận), slot trống gửi lời mời liên minh |
| 4 | `menu/bank-gui.yml` | Chest 27 slot | Ngân hàng team: 7 nút nạp (`$1` → `$1M`), 7 nút rút (`$1` → `$1M`), nút hướng dẫn và quay lại |
| 5 | `menu/home-gui.yml` | Chest 36 slot | Danh sách nhà chung phân trang: chuột trái dịch chuyển async có đếm ngược, shift-click xóa (có xác nhận), nút tạo home |
| 6 | `menu/settings-gui.yml` | Chest 9 slot | Cài đặt team: đổi tag, mở bảng màu, bật/tắt Friendly Fire (đổi len xanh/đỏ động) |
| 7 | `menu/color-gui.yml` | Chest 45 slot | Chọn màu đại diện team phân trang: glow màu đang chọn, kiểm tra permission khóa màu |
| 8 | `menu/mailbox-gui.yml` | Chest 36 slot | Hộp thư lời mời team & liên minh: chuột trái chấp nhận, chuột phải từ chối |
| 9 | `menu/stats-gui.yml` | Chest 27 slot | Chọn 1 trong 8 loại thống kê: `kills`, `deaths`, `mobs_killed`, `blocks_broken`, `blocks_placed`, `money`, `playtime`, `level` |
| 10 | `menu/playerstats-gui.yml` | Chest 36 slot | Xếp hạng thành viên trong team theo chỉ số đã chọn |
| 11 | `menu/confirm-gui.yml` | **Hopper 5 slot** | Hộp thoại xác nhận (`bbbbc`) cho tạo/rời team, kick, đổi tag, xóa home, hủy liên minh |
| 12 | `menu/enderchest-gui.yml` | Chest 36 slot (mặc định 4 hàng) | Rương Ender chung của team, lưu trữ an toàn bằng `ItemStack.serializeAsBytes()` |
| 13 | `menu/leaderboard-gui.yml` | Chest 54 slot | Bảng xếp hạng top team theo điểm (`kills`, `deaths`, `bank`) |

---

## Hệ thống lệnh

### Lệnh người chơi
- `/team` (`/teams`, `/team gui`) — Mở menu chính của team.
- `/team help` — Xem danh sách lệnh.
- `/team create [tag]` — Tạo team mới (không nhập `[tag]` sẽ hỏi qua chat).
- `/team invite <player>` — Mời người chơi vào team.
- `/team accept <player>` — Chấp nhận lời mời vào team hoặc liên minh.
- `/team deny <player>` — Từ chối lời mời.
- `/team leave` (`/team quit`) — Rời team (hoặc giải tán nếu là Leader và rương Ender trống).
- `/team kick <player>` — Đuổi thành viên.
- `/team promote <player>` — Thăng chức thành viên.
- `/team demote <player>` — Giáng chức thành viên.
- `/team home [name]` — Mở menu Home hoặc dịch chuyển tới home chỉ định.
- `/team sethome <name>` — Đặt home team (chỉ chữ & số, tối đa 16 ký tự).
- `/team delhome <name>` (`deletehome`, `removehome`) — Xóa home team.
- `/team enderchest` (`/team ec`) — Mở rương Ender chung của team.
- `/team bank [deposit|withdraw <amount>]` — Mở menu Bank hoặc nạp/rút nhanh.
- `/team stats` — Mở menu thống kê team.
- `/team allies` — Mở menu đồng minh.
- `/team ally add <player>` — Gửi lời mời liên minh tới người chơi thuộc team khác.
- `/team ally remove <teamTag>` — Hủy liên minh với team khác.
- `/team info [teamTag]` — Xem thông tin team.
- `/team leaderboard` (`/team top`) — Mở bảng xếp hạng team.
- `/team tag <newTag>` — Đổi tag team (chỉ Leader).
- `/team color [colorKey]` — Mở menu màu hoặc chọn nhanh màu team.
- `/teamchat [message]` (`/tc`) — Bật/tắt chế độ chat team hoặc gửi 1 tin nhắn.
- `/allychat [message]` (`/ac`) — Bật/tắt chế độ chat liên minh hoặc gửi 1 tin nhắn.

### Lệnh quản trị (`sochillteam.admin` hoặc `team.admin`)
- `/teamadmin help` (`/ta help`) — Xem trợ giúp lệnh admin.
- `/teamadmin delete <teamTag>` (`remove`) — Giải tán team và xuất log vào `plugins/SoChillTeam/adminLogs/`.
- `/teamadmin inspect <teamTag>` — Mở GUI team ở chế độ Admin Inspect (xem & quản lý trực tiếp; trên console in dạng chữ).
- `/teamadmin check <player>` — Kiểm tra người chơi đang ở team nào.
- `/teamadmin unally <team1> <team2>` — Hủy liên minh giữa 2 team.
- `/teamadmin enderchest <player|teamTag>` (`ec`) — Mở rương Ender chung của team.
- `/teamadmin spy` — Bật/tắt theo dõi Team Chat & Ally Chat.
- `/teamreload` — Nạp lại `settings.yml`, `database.yml`, `sounds.yml`, `language.yml`, 13 file `menu/*.yml` và làm mới bảng xếp hạng.

---

## Phân quyền (Permissions)

| Permission | Mặc định | Công dụng |
|---|---|---|
| `sochillteam.admin` | `op` | Toàn quyền admin (bao gồm `team.admin`) |
| `team.admin` | `op` | Quyền admin tương thích cũ |
| `sochillteam.members.<số>` | — | Giới hạn số thành viên tối đa (hỗ trợ cả `zelteams.members.<số>`) |
| `sochillteam.homes.<số>` | — | Giới hạn số home tối đa (hỗ trợ cả `zelteams.homes.<số>`) |
| `sochillteam.allies.<số>` | — | Giới hạn số đồng minh tối đa (hỗ trợ cả `zelteams.allies.<số>`) |
| `sochillteam.color.<key>` | — | Mở khóa màu team bị giới hạn quyền (ví dụ: `sochillteam.color.red`, `sochillteam.color.dark_red`) |

---

## PlaceholderAPI

Plugin đăng ký song song **2 tiền tố**: `%sochillteam_<placeholder>%` và `%zelteams_<placeholder>%`.

### Placeholder theo người chơi
- `has_team` — Có trong team hay chưa (`Yes`/`No` theo `language.yml`).
- `tag` — Tag team thô.
- `tag_formatted` — Tag team áp mẫu `Plugin-Settings.placeholders.team-tag`.
- `color` — Mã màu team (`&c`, `&#RRGGBB`, ...).
- `colored_tag` — Mã màu ghép với tag team.
- `role` — Tên vai trò của người chơi trong team.
- `owner` — Tên Leader team.
- `members_count` / `members_online` / `max_members` — Số thành viên hiện tại / đang online / tối đa.
- `bank` / `bank_formatted` — Số dư ngân hàng (dạng số / dạng rút gọn K/M/B/T).
- `kills` / `deaths` / `kdr` — Tổng mạng hạ gục / tử vong / tỉ lệ KDR của team.
- `score` / `rank` — Điểm và thứ hạng team.
- `allies_count` / `allies` — Số đồng minh / danh sách tag đồng minh.
- `friendly_fire` — Trạng thái bắn đồng đội (`true`/`false`).

### Placeholder bảng xếp hạng (không cần người xem ở trong team)
- `top_<n>` — Dòng bảng xếp hạng theo mẫu `misc-leaderboard-papi-format`.
- `top_tag_<n>` — Tag team hạng `n`.
- `top_score_<n>` — Điểm team hạng `n`.
- `top_kills_<n>` — Tổng kills team hạng `n`.
- `top_bank_<n>` — Số dư ngân hàng team hạng `n`.

---

## Cấu hình Database (`database.yml`)

```yaml
Leaderboard-Refresh-Rate: 45
Database-Type: SQLite # Đổi thành MySQL nếu dùng MySQL
MySQL:
  host: localhost
  user: root
  password: ''
  database: teams
  port: 3306
  max-pool: 15
  use-ssl: false
```

- Khi dùng `SQLite`, dữ liệu được lưu tại `plugins/SoChillTeam/data.db` (chế độ WAL).
- Khi dùng `MySQL`, plugin kết nối qua HikariCP với cache PreparedStatement.
- Đổi `Database-Type` cần khởi động lại server (không áp dụng live qua `/teamreload`).

---

## Tự build từ mã nguồn

Yêu cầu **JDK 17+** và **Maven 3.8+**:

```bash
mvn -B clean test package
```

File JAR xuất ra tại: `target/SoChillTeam-1.0.1.jar`.

---

## Lưu ý
- Plugin hiện chưa tích hợp công cụ chuyển đổi dữ liệu từ plugin cũ (BetterTeams / SimpleClans / UltimateClans).
- Đã kiểm thử tự động bằng JUnit 5 (12/12 tests pass); nên thử nghiệm trên môi trường staging trước khi đưa vào server production.

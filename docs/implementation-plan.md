# HomeNest Booking — Implementation & Verification Plan

Kế hoạch chia nhỏ theo từng mốc độc lập, mỗi mốc có phạm vi rõ ràng, cách kiểm chứng cụ thể và tương ứng một commit Git sạch.

---

## Mốc 0 — Khởi tạo mốc gốc (Đã hoàn thành)
- **Commit:** `a89624c` (`chore: initial starter kit`).
- **Kiểm chứng:** `git status` sạch, `.env` không nằm trong repo.

---

## Mốc 1 — Tài liệu quy ước, đặc tả và kế hoạch (Commit 2)
- **Đầu ra:**
  - `docs/project-conventions.md`
  - `docs/specification.md` (gồm quy tắc tự quyết mục 4.3: đổi phòng cùng hạng)
  - `docs/implementation-plan.md`
- **Cách kiểm chứng:** Đối chiếu đủ tiêu chí mục 4.5 và thang điểm 6 (quy ước cụ thể kiểm chứng được, đặc tả rõ edge cases + out of scope + quyết định 4.3, kế hoạch có cách kiểm từng bước).
- **Commit dự kiến:** `docs: add project conventions, specification, and implementation plan`.

---

## Mốc 2 — Mục 4.1: Sửa lọc ngày, thêm lọc `minNights` và Nhận phòng (Commit 3)
- **Backend:**
  - `BookingService`: sửa điều kiện lọc `date` thành `!checkInDate.isAfter(date) && checkOutDate.isAfter(date)`; thêm kiểm tra & lọc `minNights` (`>= 1`); thêm `checkIn(Long bookingId)`.
  - `BookingController`: nhận thêm query param `minNights` ở `GET /api/bookings`; thêm `POST /api/bookings/{id}/check-in`.
  - `BookingServiceTest`: viết JUnit test cho lọc `date`, lọc `minNights` (hợp lệ + lỗi `0`, `-1`, `2.5`, `abc`), kết hợp bộ lọc, và `checkIn` (đúng ngày, đến trễ, chưa tới ngày, đã tới ngày trả, sai trạng thái, không tồn tại).
- **Frontend:**
  - `bookingsApi.js`: truyền `minNights` trong `fetchBookings`, thêm `checkInBooking(id)`.
  - `App.jsx`: thêm ô nhập số đêm tối thiểu và nút **Nhận phòng**.
- **Cách kiểm chứng:**
  1. `.\gradlew.bat test` đạt 100%.
  2. Nạp `database/init.sql` gốc, chạy Backend, kiểm chứng bằng `curl.exe`:
     - `GET /api/bookings?date=2026-12-18` (có `#1`, không có `#4`).
     - `GET /api/bookings?minNights=3&status=BOOKED` (trả `#6, #12, #20`).
     - `GET /api/bookings?minNights=2.5` → `400`.
     - `POST /api/bookings/1/check-in` → `200` (`CHECKED_IN`), `POST /api/bookings/14/check-in` → `200` (khách đến trễ), `POST /api/bookings/2/check-in` → `409`, `POST /api/bookings/999/check-in` → `404`.
- **Commit dự kiến:** `feat: fix date filter, add minNights filter and booking check-in`.

---

## Mốc 3 — Mục 4.2: Đổi ngày nhận phòng có tính phí và lưu lịch sử MySQL (Commit 4)
- **Backend & MySQL:**
  - Thêm Entity `DateChangeLog` (`@Table(name = "date_change_logs")`), `DateChangeLogRepository`, `ChangeDateRequest`.
  - `BookingService`: thêm `getBookingDetail(id)` và `@Transactional changeCheckInDate(id, rawNewCheckInDate)` (đủ rule 7 ngày / 3–6 ngày / 0–2 ngày, tối đa 2 lần, kiểm trùng chỉ với `ACTIVE_STATUSES`, cộng `changeFee` đúng 1 lần, ghi `date_change_logs`).
  - `BookingController`: thêm `GET /api/bookings/{id}` và `POST /api/bookings/{id}/change-date`.
  - Bổ sung JUnit test bao phủ toàn bộ biên (7 ngày, 6 ngày, 3 ngày, 2 ngày, 0 ngày, sát ngày trả, đơn `CANCELLED` không chặn, lần đổi 3, ngày mới sai/quá khứ/trùng cũ, đã qua ngày nhận phòng).
- **Frontend:**
  - `bookingsApi.js`: thêm `fetchBookingDetail(id)` và `changeBookingDate(id, newCheckInDate)`.
  - `App.jsx` + `styles.css`: thêm nút **Đổi ngày** và **Lịch sử** kèm khu vực hiển thị lịch sử đổi ngày lấy từ MySQL.
- **Cách kiểm chứng:**
  1. `.\gradlew.bat test` đạt 100%.
  2. Chạy thật Backend + MySQL, kiểm thử `curl.exe` cho cả ca thành công (báo trước ≥ 7 ngày `#5`, 3–6 ngày `#6`, 0–2 ngày `#2`) và ca lỗi (trùng đơn khác cùng phòng, đổi lần 3 `#9`, ngày mới sai, ngày cũ đã qua `#14`, xem `GET /api/bookings/{id}` và xác minh lưu trong bảng `date_change_logs`).
- **Commit dự kiến:** `feat: add check-in date change with fee calculation and MySQL history`.

---

## Mốc 4 — Mục 4.3: Huỷ đặt phòng, Đổi phòng cùng hạng và Báo cáo theo ngày (Commit 5)
- **Backend:**
  - Thêm `ChangeRoomRequest`, `DailyReportResponse`, `ReportController`.
  - `BookingService`: thêm `cancelBooking(id)`, `changeRoom(id, request)` (đúng đặc tả mục 4.2 của `docs/specification.md`), và `getDailyReport(rawDate)`.
  - `BookingController`: thêm `POST /api/bookings/{id}/cancel` và `POST /api/bookings/{id}/change-room`.
  - `ReportController`: thêm `GET /api/reports/daily?date=...`.
  - Bổ sung JUnit test cho toàn bộ rule huỷ (0/1/2 đêm phạt, đơn 1 đêm chặn trần 1 đêm, sau huỷ không đổi ngày/nhận phòng được), đổi phòng cùng hạng (cả 7 TC-CR), và báo cáo ngày (làm tròn `0.5` lên, doanh thu, tiền phạt huỷ, sai/thiếu tham số).
- **Frontend:**
  - `bookingsApi.js`: thêm `cancelBooking(id)`, `changeBookingRoom(id, newRoomId)`, `fetchDailyReport(date)`.
  - `App.jsx` + `styles.css`: thêm nút **Huỷ đơn**, thao tác **Đổi phòng** (chỉ gợi ý/cho phép chọn phòng cùng hạng) và khối **Báo cáo theo ngày**.
- **Cách kiểm chứng:**
  1. `.\gradlew.bat test` đạt 100%.
  2. Chạy thật Backend + MySQL, kiểm thử `curl.exe` toàn bộ ca huỷ (`>=7`, `3-6`, `0-2`, đơn 1 đêm `#13`, đơn sai trạng thái `#3`), đổi phòng cùng hạng (`#3` → phòng 7, lỗi khác hạng, lỗi trùng phòng), báo cáo ngày (`2026-12-18`, `2026-12-16`, thiếu/sai ngày → `400`).
- **Commit dự kiến:** `feat: add booking cancellation, same-tier room change, and daily report`.

---

## Mốc 5 — Kiểm thử tích hợp UI, Review độc lập & Hoàn thiện `submission.md` (Commit 6)
- **Kiểm chứng toàn diện:**
  1. Cài dependencies và chạy `npm run build` trong `homenest-booking/frontend/` (0 lỗi).
  2. Khởi chạy Backend + Frontend trên dữ liệu `init.sql` gốc, kiểm thử thực tế trên trình duyệt các luồng 4.1–4.3, tải lại trang (F5) kiểm tra dữ liệu & lịch sử còn nguyên, Console không có lỗi đỏ.
  3. Chạy kiểm toán mã nguồn độc lập qua `security-code-reviewer` (OWASP, logic, edge cases, không sửa ngoài phạm vi).
  4. Ghi đầy đủ kết quả chạy thật, bảng 3 lỗi `sample-agent.diff`, `git log --oneline`, `git diff --stat a89624c HEAD`, `git status` và `npm run build` vào `submission.md`.
- **Commit dự kiến:** `docs: complete submission evidence and sample-agent.diff review`.

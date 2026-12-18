# HomeNest Booking — Project Conventions for AI Agents

Tệp quy ước này định nghĩa các quy chuẩn kỹ thuật và kiểm chứng bắt buộc khi phát triển dự án `homenest-booking`. Mọi quy tắc dưới đây đều **cụ thể và kiểm chứng được** bằng công cụ tự động hoặc lệnh chạy thật.

---

## 1. Tech Stack & Phạm vi thư viện
- **Backend:** Java 17, Spring Boot 3.3.5 (Spring Web + Spring Data JPA), MySQL 8, chạy bằng Gradle Wrapper (`./gradlew` / `.\gradlew.bat`) trong `homenest-booking/backend/`.
- **Frontend:** React 18 + Vite 5 trong `homenest-booking/frontend/`, gọi API qua proxy `/api` tới `http://localhost:8080`.
- **Không tự ý thêm dependency mới** vào `build.gradle` hoặc `package.json` khi các thư viện có sẵn đã đáp ứng đủ yêu cầu.

---

## 2. Quy ước đặt tên (Naming Conventions)
- **Mọi tệp, lớp, biến, hàm, bảng, cột mới phải đặt bằng tiếng Anh có nghĩa:**
  - Java classes: `PascalCase` (VD: `DateChangeLog`, `DateChangeLogRepository`, `ChangeDateRequest`, `ChangeRoomRequest`, `DailyReportResponse`, `ReportController`).
  - Java methods/fields & JSON keys: `camelCase` (VD: `newCheckInDate`, `noticeDays`, `occupiedRooms`, `occupancyRate`, `roomRevenue`, `cancellationPenalty`, `newRoomId`).
  - Database tables/columns: `snake_case` (VD: `date_change_logs`, `booking_id`, `old_check_in_date`, `new_check_in_date`, `notice_days`, `created_at`).
- Giao diện người dùng (UI labels, nút bấm, thông báo trên React) giữ tiếng Việt nhất quán với mã nguồn starter kit hiện có.

---

## 3. Bất biến nghiệp vụ (Domain Invariants)
- **Ngày hệ thống (`TODAY`):** Luôn lấy từ `BookingService.getToday()` (đọc từ `homenest.today` / `HOMENEST_TODAY=2026-12-18`). **Cấm** gọi `LocalDate.now()` trong logic nghiệp vụ.
- **Kỳ ở & số đêm:** Gồm các đêm từ `checkInDate` đến trước `checkOutDate` (`[checkInDate, checkOutDate)`). Số đêm = `ChronoUnit.DAYS.between(checkInDate, checkOutDate)`.
- **Trùng phòng:** Hai đơn cùng phòng trùng nhau khi `checkInA < checkOutB && checkInB < checkOutA`. **Chỉ** các đơn có trạng thái `BOOKED` hoặc `CHECKED_IN` (`ACTIVE_STATUSES`) mới giữ phòng; đơn `CANCELLED` và `CHECKED_OUT` **không** giữ phòng.
- **Số ngày báo trước:** `noticeDays = ChronoUnit.DAYS.between(today, checkInDate)` (tức `checkInDate - TODAY`).
- **Tiền tệ (VND):** Luôn lưu và trả về số nguyên (`int`), làm tròn đến đồng bằng `Math.round(...)`.
- **Không viết cứng dữ liệu mẫu:** Không hardcode ID phòng, ID đơn, tên khách, ngày cố định hay mức giá từ `init.sql` trong mã nguồn sản phẩm.

---

## 4. Quy ước API & Xử lý lỗi
- Mọi lỗi trả về định dạng JSON thống nhất: `{ "error": "<clear English message>" }` thông qua `ApiException` và `GlobalExceptionHandler`.
- Mã HTTP chuẩn:
  - `200 OK` / `201 Created`: thao tác thành công.
  - `400 Bad Request`: thiếu tham số bắt buộc, sai định dạng ngày (`YYYY-MM-DD`), ngày không tồn tại trên lịch, `minNights` không phải số nguyên `>= 1`, `newCheckInDate < TODAY`, `newCheckInDate == checkInDate` hiện tại, `newRoomId` thiếu hoặc trùng phòng hiện tại, payload JSON sai.
  - `404 Not Found`: `bookingId` hoặc `roomId` / `newRoomId` không tồn tại trong CSDL.
  - `409 Conflict`: vi phạm trạng thái (`status`) hoặc quy tắc nghiệp vụ (nhận phòng chưa tới ngày / đã tới ngày trả, đổi ngày đã quá ngày nhận phòng, vượt quá 2 lần đổi, trùng lịch phòng, huỷ đơn đã qua ngày nhận phòng, đổi sang phòng khác hạng hoặc phòng đích bị trùng lịch).
- Mọi thao tác cập nhật nhiều bảng (như đổi ngày + ghi `date_change_logs`) bắt buộc đặt trong `@Transactional`.

---

## 5. Quy ước CSDL & Tệp được bảo vệ
- **Không sửa** `homenest-booking/database/init.sql` (để backend luôn chạy được với `init.sql` gốc khi chấm bài).
- Bảng lịch sử mới (`date_change_logs`) được khai báo qua JPA `@Entity` và tự khởi tạo bởi `spring.jpa.hibernate.ddl-auto=update`.
- **Không sửa** `sample-agent.diff`.
- **Không sửa** `HOMENEST_TODAY=2026-12-18` trong `homenest-booking/.env`.

---

## 6. Quy ước Git & Tiêu chuẩn kiểm chứng
- **Không bao giờ commit:** `.env`, `backend/build/`, `backend/.gradle/`, `backend/bin/`, `frontend/node_modules/`, `frontend/dist/`, `*.log`.
- **Tiến độ commit:** Commit đầu tiên là starter kit nguyên bản; chia tối thiểu 3 commit theo từng mốc tính năng (tài liệu → 4.1 → 4.2 → 4.3 → bằng chứng `submission.md`).
- **Tiêu chuẩn hoàn thành mỗi bước (Definition of Done):**
  1. Unit/Integration test (`.\gradlew.bat test`) đạt 100%.
  2. Chạy thật Backend trên MySQL đã nạp `init.sql` gốc và kiểm thử `curl.exe` cả ca thành công lẫn ca lỗi.
  3. Chạy `npm run build` trong `homenest-booking/frontend/` không lỗi, kiểm tra thao tác trên trình duyệt không lỗi Console và giữ dữ liệu sau khi tải lại trang (F5).
  4. `git status` sạch và `git diff --stat <initial-commit> HEAD` không có tệp sửa ngoài phạm vi.

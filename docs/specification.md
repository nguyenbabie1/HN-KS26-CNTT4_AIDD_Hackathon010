# HomeNest Booking — Functional Specification (Exam 10)

Tài liệu đặc tả nghiệp vụ chi tiết cho hệ thống `homenest-booking`, bao gồm các quy tắc mục 4.1, 4.2, 4.3, toàn bộ trường hợp biên (edge cases), phạm vi không làm (out of scope) và **quyết định tự chọn cho trường hợp đổi sang phòng khác cùng hạng**.

---

## 1. Phạm vi không làm (Out of Scope)
Để giữ mã nguồn gọn, đúng trọng tâm và không sửa lan ra ngoài yêu cầu, các hạng mục sau **không thực hiện**:
- Xác thực, phân quyền người dùng (Login/JWT/Roles).
- Tích hợp cổng thanh toán trực tuyến hoặc thu/hoàn tiền thực tế.
- Chức năng trả phòng (`CHECKED_OUT`) hoặc tạo/sửa/xóa danh mục phòng.
- Đổi sang phòng **khác hạng** (`STANDARD` ↔ `DELUXE`).
- Sửa nội dung `homenest-booking/database/init.sql`, `sample-agent.diff` hoặc giá trị `HOMENEST_TODAY=2026-12-18`.

---

## 2. Mục 4.1 — Lọc theo ngày, lọc theo số đêm tối thiểu và Nhận phòng

### 2.1. `GET /api/bookings?status=&minNights=&date=`
- Trả về `{ "bookings": [...] }` sắp xếp tăng dần theo `id`.
- **Lọc `status` (có sẵn, giữ nguyên):** nếu có và khác rỗng, phải thuộc `BookingStatus`; sai → `400`.
- **Sửa lỗi lọc `date`:**
  - Nếu có và khác rỗng, kiểm tra định dạng chặt `YYYY-MM-DD` và ngày lịch hợp lệ; sai → `400`.
  - Giữ các đơn thỏa: `checkInDate <= date < checkOutDate` (`!checkInDate.isAfter(date) && checkOutDate.isAfter(date)`).
  - Edge cases:
    - Đơn nhận phòng đúng ngày `date` (VD `#1`: `2026-12-18` → `2026-12-20` khi lọc `2026-12-18`) → **CÓ** trong kết quả.
    - Đơn trả phòng đúng ngày `date` (VD `#4`: `2026-12-17` → `2026-12-18` khi lọc `2026-12-18`) → **KHÔNG** có trong kết quả.
- **Lọc `minNights`:**
  - Nếu có và khác rỗng, phải là số nguyên dương `>= 1` (chỉ chấp nhận chuỗi số nguyên dương, không chấp nhận `0`, số âm `-1`, số thập phân `2.5`, chữ `abc`); sai → `400`.
  - Giữ các đơn có `nights = ChronoUnit.DAYS.between(checkInDate, checkOutDate) >= minNights` (đơn đúng bằng `minNights` đêm vẫn được giữ).
- **Kết hợp bộ lọc:** Khi gửi nhiều tham số (`status`, `minNights`, `date`), đơn phải thỏa **đồng thời tất cả** điều kiện (AND). VD với `init.sql`: `minNights=3&status=BOOKED` trả về `#6`, `#12`, `#20`.

### 2.2. Nhận phòng — `POST /api/bookings/{id}/check-in`
- Chuyển trạng thái đơn từ `BOOKED` sang `CHECKED_IN`, trả về `{ "booking": ... }`.
- **Quy tắc & Edge cases:**
  - Không tìm thấy đơn theo `id` → `404`.
  - Đơn không ở trạng thái `BOOKED` (`CHECKED_IN`, `CHECKED_OUT`, `CANCELLED`) → `409`.
  - Kiểm tra cửa sổ ngày nhận phòng: chỉ hợp lệ khi `checkInDate <= TODAY < checkOutDate` (`!today.isBefore(checkInDate) && today.isBefore(checkOutDate)`).
    - Nhận phòng đúng ngày nhận phòng (`#1`: `12-18` → `12-20`) → hợp lệ (`200`).
    - Khách đến trễ nhưng chưa tới ngày trả phòng (`#14`: `12-17` → `12-19`, `TODAY = 12-18`) → hợp lệ (`200`).
    - Chưa tới ngày nhận phòng (`TODAY < checkInDate`, VD `#2`: `12-19` → `12-21`) → `409`.
    - Hôm nay đã là ngày trả phòng hoặc sau ngày trả phòng (`TODAY >= checkOutDate`) → `409`.

---

## 3. Mục 4.2 — Đổi ngày nhận phòng có tính phí và lưu lịch sử

### 3.1. `POST /api/bookings/{id}/change-date`
- Request body: `{ "newCheckInDate": "YYYY-MM-DD" }`.
- Response (`200 OK`): `{ "booking": ..., "fee": <int>, "history": [ ... ] }`.
- **Thứ tự kiểm tra & Edge cases:**
  1. Tìm booking theo `id`: không tồn tại → `404`.
  2. Kiểm tra `newCheckInDate`: thiếu, sai định dạng `YYYY-MM-DD`, ngày không tồn tại trên lịch (VD `2026-02-30`), hoặc `< TODAY` → `400`.
  3. Trạng thái đơn phải là `BOOKED`; khác `BOOKED` (`CHECKED_IN`, `CHECKED_OUT`, `CANCELLED`) → `409`.
  4. `newCheckInDate` bằng đúng `checkInDate` hiện tại → `400`.
  5. Ngày nhận phòng hiện tại đã qua (`oldCheckInDate.isBefore(TODAY)`) → `409`. (Đúng ngày `TODAY` vẫn đổi được với `noticeDays = 0`).
  6. Số lần đổi hiện tại `changeCount >= 2` → `409` (chặn đổi lần 3, VD đơn `#9`).
  7. Giữ nguyên số đêm: `nights = ChronoUnit.DAYS.between(oldCheckInDate, oldCheckOutDate)`, `newCheckOutDate = newCheckInDate.plusDays(nights)`.
  8. Kiểm tra trùng phòng: chỉ kiểm tra với các đơn cùng `room_id`, khác `booking.id`, có trạng thái `BOOKED` hoặc `CHECKED_IN`.
     - Nếu có giao đêm (`staysOverlap`) → `409`.
     - Đơn khác `CANCELLED` hoặc `CHECKED_OUT` **không** chặn đổi ngày.
     - Đơn khác nhận phòng đúng `newCheckOutDate` hoặc trả phòng đúng `newCheckInDate` **không** bị coi là trùng.
- **Công thức tính phí đổi ngày:**
  - `noticeDays = ChronoUnit.DAYS.between(TODAY, oldCheckInDate)`.
  - `noticeDays >= 7` → `fee = 0`.
  - `3 <= noticeDays <= 6` → `fee = (int) Math.round(roomCharge * 0.10)`.
  - `0 <= noticeDays <= 2` → `fee = (int) Math.round(roomCharge * 0.25)`.
- **Cập nhật dữ liệu (`@Transactional`):**
  - Cập nhật `checkInDate = newCheckInDate`, `checkOutDate = newCheckOutDate`.
  - Tăng `changeCount = changeCount + 1`.
  - Cộng dồn `changeFee = changeFee + fee` (chính xác 1 lần).
  - Thêm 1 bản ghi vào bảng MySQL `date_change_logs` (`booking_id`, `old_check_in_date`, `new_check_in_date`, `notice_days`, `fee`, `created_at = TODAY`).

### 3.2. `GET /api/bookings/{id}`
- Không tìm thấy đơn → `404`.
- Trả về `{ "booking": ..., "history": [ ... ] }` với `history` là danh sách `date_change_logs` của đơn sắp xếp tăng dần theo `id` (tải lại trang trên giao diện vẫn giữ nguyên lịch sử từ MySQL).

---

## 4. Mục 4.3 — Huỷ đặt phòng, Quy tắc tự quyết đổi phòng cùng hạng và Báo cáo theo ngày

### 4.1. Huỷ đặt phòng — `POST /api/bookings/{id}/cancel`
- Response (`200 OK`): `{ "booking": ..., "cancelFee": <int>, "refundAmount": <int> }`.
- **Quy tắc & Edge cases:**
  - Không tìm thấy đơn → `404`.
  - Trạng thái khác `BOOKED` (`CHECKED_IN`, `CHECKED_OUT`, `CANCELLED`) → `409`.
  - Đã qua ngày nhận phòng (`checkInDate.isBefore(TODAY)`) → `409`. (Huỷ đúng ngày nhận phòng `checkInDate.equals(TODAY)` hợp lệ với `noticeDays = 0`).
  - `noticeDays = ChronoUnit.DAYS.between(TODAY, checkInDate)`:
    - `>= 7` ngày: `0` đêm phạt.
    - `3..6` ngày: `1` đêm phạt.
    - `0..2` ngày: `2` đêm phạt.
  - Chặn trần: `penaltyNights = Math.min(rawPenaltyNights, (int) nights)` (số đêm phạt không vượt quá số đêm của đơn; VD đơn `#13` 1 đêm, báo trước 1 ngày → phạt tối đa 1 đêm = `850.000`, hoàn `0`).
  - `cancelFee = penaltyNights * nightlyRate`.
  - `refundAmount = roomCharge - cancelFee` (phí đổi ngày `changeFee` đã thu trước đó không hoàn lại).
  - Cập nhật `status = CANCELLED`, `cancelFee`, `refundAmount`, `cancelledDate = TODAY`.
  - Sau khi `CANCELLED`: gọi đổi ngày, nhận phòng hoặc huỷ lại đều trả `409`.

### 4.2. Quy tắc tự quyết (Mục 4.3): Đổi sang phòng khác cùng hạng
- **Câu hỏi nghiệp vụ cần quyết định:**
  Khi khách muốn đổi sang một phòng khác **cùng hạng** (VD phòng hiện tại bị hỏng điều hoà hoặc khách muốn chuyển sang phòng cùng hạng `STANDARD`/`DELUXE`):
  1. Có cho phép đổi không?
  2. Đơn ở trạng thái nào được phép đổi?
  3. Giá đêm giữa hai phòng cùng hạng khác nhau thì tính tiền thế nào?
  4. Thao tác này có tính vào số lần đổi ngày (`changeCount`) và phí đổi ngày (`changeFee`) không?

- **Quyết định nghiệp vụ của nhóm/cá nhân:**
  1. **Cho phép đổi sang phòng khác cùng hạng** qua endpoint `POST /api/bookings/{id}/change-room` với payload `{ "newRoomId": <Long> }`.
  2. **Trạng thái được phép đổi:** Chỉ cho phép đơn ở trạng thái **`BOOKED`** hoặc **`CHECKED_IN`**. Đơn ở trạng thái `CHECKED_OUT` hoặc `CANCELLED` trả `409 Conflict`.
  3. **Điều kiện phòng đích:**
     - `newRoomId` bắt buộc phải có (thiếu/null → `400`).
     - Phòng đích phải tồn tại trong CSDL (không tồn tại → `404`).
     - Phòng đích phải **khác** phòng hiện tại của đơn (trùng phòng hiện tại → `400`).
     - Phòng đích phải **cùng hạng phòng (`roomType`)** với phòng hiện tại (`STANDARD` chỉ đổi sang `STANDARD`, `DELUXE` chỉ đổi sang `DELUXE`; khác hạng → `409`).
     - Phòng đích phải **trống** trong toàn bộ kỳ ở `[checkInDate, checkOutDate)` hiện tại của đơn (không trùng bất kỳ đơn `BOOKED` hoặc `CHECKED_IN` nào khác; trùng lịch → `409`).
  4. **Cách tính tiền khi giá đêm hai phòng khác nhau:** **Giữ nguyên `nightlyRate` và `roomCharge` đã thanh toán ban đầu** của đơn (không thu thêm phụ phí và không hoàn tiền chênh lệch).
  5. **Số lần đổi & phí đổi:** **Không tính vào `changeCount` và không thu `changeFee`** (giữ nguyên số lần đổi ngày và tổng phí đổi ngày hiện tại).
  6. **Kết quả trả về (`200 OK`):** Cập nhật `booking.room = newRoom`, lưu vào MySQL, trả về `{ "booking": saved, "previousRoomId": oldRoomId, "newRoomId": newRoomId }`.

- **Lý do của quyết định:**
  - Tình huống phổ biến nhất của đổi phòng cùng hạng là xử lý sự cố vận hành (hỏng điều hoà, rò rỉ nước, ồn ào) khi khách đang ở (`CHECKED_IN`) hoặc sắp đến (`BOOKED`). Từ chối hoàn toàn sẽ làm lễ tân không xử lý được nghiệp vụ thực tế.
  - Giữ nguyên tiền phòng đã trả giúp quy trình hỗ trợ sự cố nội bộ diễn ra nhanh gọn, minh bạch, không phát sinh giao dịch hoàn/thu phức tạp hay làm thay đổi doanh thu đã chốt của đơn.
  - Không tính vào `changeCount` vì đây là đổi phòng vận hành, khác bản chất với việc khách thay đổi lịch nhận phòng.

- **Các ca kiểm (Test Cases) cho đổi phòng cùng hạng:**
  - **TC-CR1 (Thành công — `CHECKED_IN`):** Đơn `#3` (phòng 5 `DELUXE`, `CHECKED_IN`, `12-16` → `12-19`, `roomCharge = 2.400.000`) đổi sang phòng 7 (`DELUXE`, trống giai đoạn `12-16` → `12-19`) → `200`, `booking.room.id = 7`, `nightlyRate` giữ `800.000`, `roomCharge` giữ `2.400.000`, `changeCount` giữ `0`.
  - **TC-CR2 (Thành công — `BOOKED`):** Đơn `#1` (phòng 1 `STANDARD`, `BOOKED`, `12-18` → `12-20`) đổi sang phòng 4 (`STANDARD`, trống `12-18` → `12-20`) → `200`, đổi phòng thành công và giữ nguyên giá `400.000` / `800.000`.
  - **TC-CR3 (Lỗi khác hạng → `409`):** Đơn `#1` (`STANDARD`) đổi sang phòng 5 (`DELUXE`) → `409`.
  - **TC-CR4 (Lỗi phòng đích bị trùng lịch → `409`):** Đơn `#1` (`STANDARD`, `12-18` → `12-20`) đổi sang phòng 2 (`STANDARD`, đang có đơn `#2` `BOOKED` `12-19` → `12-21`) → `409`.
  - **TC-CR5 (Lỗi trạng thái không hợp lệ → `409`):** Đơn `#10` (`CHECKED_OUT`) hoặc `#11` (`CANCELLED`) gọi đổi phòng → `409`.
  - **TC-CR6 (Lỗi cùng phòng hiện tại / thiếu `newRoomId` → `400`):** Đổi sang chính phòng hiện tại hoặc không gửi `newRoomId` → `400`.
  - **TC-CR7 (Lỗi không tồn tại → `404`):** `bookingId` hoặc `newRoomId` không tồn tại → `404`.

### 4.3. Báo cáo theo ngày — `GET /api/reports/daily?date=YYYY-MM-DD`
- **Validation:** Thiếu `date`, rỗng, sai định dạng `YYYY-MM-DD` hoặc ngày không hợp lệ → `400`.
- **Tính toán cho ngày `D`:**
  - Tập đơn có khách đêm `D`: tất cả đơn có `status != CANCELLED` và `checkInDate <= D < checkOutDate`.
  - `occupiedRooms`: số lượng đơn thuộc tập trên.
  - `totalRooms`: tổng số phòng trong bảng `rooms`.
  - `occupancyRate` (%): `totalRooms == 0 ? 0 : (int) Math.round(occupiedRooms * 100.0 / totalRooms)` (`0.5` làm tròn lên; VD `3 / 8 = 37.5%` → `38`).
  - `roomRevenue`: tổng `nightlyRate` của các đơn thuộc tập có khách đêm `D`.
  - `cancellationPenalty`: tổng `cancelFee` của các đơn có `status == CANCELLED` và `cancelledDate != null && cancelledDate.equals(D)`.
- **Response (`200 OK`):**
  ```json
  {
    "date": "2026-12-18",
    "occupiedRooms": 3,
    "totalRooms": 8,
    "occupancyRate": 38,
    "roomRevenue": 2200000,
    "cancellationPenalty": 0
  }
  ```

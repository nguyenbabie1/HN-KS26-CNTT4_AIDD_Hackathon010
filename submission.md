# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 10
- **Họ và tên:** Đoàn Trung Nguyên
- **Lớp:** HN-KS26-CNTT4
- **Link repository GitHub:** https://github.com/nguyenbabie1/HN-KS26-CNTT4_AIDD_Hackathon010.git
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** OpenJDK 17.0.20 (Temurin), Node.js v22.18.0 (npm 11.5.2)

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp khách đổi sang phòng khác cùng hạng (mục 4.3):

```text
- Quy ước dự án cho agent (cụ thể, kiểm chứng được): docs/project-conventions.md
- Đặc tả nghiệp vụ (gồm trường hợp biên & phạm vi không làm): docs/specification.md
- Kế hoạch chia việc theo từng mốc có cách kiểm chứng: docs/implementation-plan.md
- Quyết định về trường hợp khách đổi sang phòng khác cùng hạng (mục 4.3):
  Tệp: docs/specification.md — Mục "4.2. Quy tắc tự quyết (Mục 4.3): Đổi sang phòng khác cùng hạng"
  (Tóm tắt: Cho phép đổi phòng cùng hạng qua POST /api/bookings/{id}/change-room với đơn BOOKED hoặc CHECKED_IN; phòng đích phải tồn tại, khác phòng hiện tại, cùng roomType và trống lịch; giữ nguyên nightlyRate, roomCharge ban đầu và không tính vào changeCount/changeFee).
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Lọc theo ngày, theo số đêm, nhận phòng)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: lọc ngày `2026-12-18`, lọc số đêm tối thiểu, số đêm sai, nhận phòng đơn chưa tới ngày, nhận phòng đơn không tồn tại).

```shell
# Nạp lại dữ liệu mẫu gốc từ homenest-booking/database/init.sql (8 phòng, 21 đơn) và chạy .\gradlew.bat bootRun
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/health"
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/bookings?date=2026-12-18"
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/bookings?minNights=3&status=BOOKED"
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/bookings?minNights=2.5"
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/1/check-in"
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/14/check-in"
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/2/check-in"
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/999/check-in"
```

```text
=== HEALTH ===
{"today":"2026-12-18","ok":true}
HTTP_STATUS:200

=== 4.1.1 filter date=2026-12-18 (gồm đơn #1 nhận đúng 12-18, loại đơn #4 trả 12-18) ===
{"bookings":[{"id":1,"room":{"id":1,"name":"Room 101","roomType":"STANDARD","nightlyRate":400000},"guestName":"Nguyen Minh Anh","checkInDate":"2026-12-18","checkOutDate":"2026-12-20","nightlyRate":400000,"roomCharge":800000,"status":"BOOKED","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null},{"id":3,"room":{"id":5,"name":"Room 201","roomType":"DELUXE","nightlyRate":800000},"guestName":"Le Thu Ha","checkInDate":"2026-12-16","checkOutDate":"2026-12-19","nightlyRate":800000,"roomCharge":2400000,"status":"CHECKED_IN","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null},{"id":14,"room":{"id":8,"name":"Room 204","roomType":"DELUXE","nightlyRate":1000000},"guestName":"Cao Minh Tri","checkInDate":"2026-12-17","checkOutDate":"2026-12-19","nightlyRate":1000000,"roomCharge":2000000,"status":"BOOKED","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null}]}
HTTP_STATUS:200

=== 4.1.2 filter minNights=3&status=BOOKED (trả về #6, #12, #20) ===
{"bookings":[{"id":6,"room":{"id":4,"name":"Room 104","roomType":"STANDARD","nightlyRate":550000},"guestName":"Vo Lan Chi","checkInDate":"2026-12-22","checkOutDate":"2026-12-25","nightlyRate":550000,"roomCharge":1650000,"status":"BOOKED","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null},{"id":12,"room":{"id":3,"name":"Room 103","roomType":"STANDARD","nightlyRate":500000},"guestName":"Trinh Van Long","checkInDate":"2026-12-20","checkOutDate":"2026-12-23","nightlyRate":500000,"roomCharge":1500000,"status":"BOOKED","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null},{"id":20,"room":{"id":5,"name":"Room 201","roomType":"DELUXE","nightlyRate":800000},"guestName":"To Gia Bao","checkInDate":"2026-12-27","checkOutDate":"2026-12-30","nightlyRate":800000,"roomCharge":2400000,"status":"BOOKED","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null}]}
HTTP_STATUS:200

=== 4.1.3 filter minNights=2.5 (giá trị sai -> 400) ===
{"error":"minNights must be an integer >= 1"}
HTTP_STATUS:400

=== 4.1.4 check-in #1 (nhận phòng đúng ngày -> 200) ===
{"booking":{"id":1,"room":{"id":1,"name":"Room 101","roomType":"STANDARD","nightlyRate":400000},"guestName":"Nguyen Minh Anh","checkInDate":"2026-12-18","checkOutDate":"2026-12-20","nightlyRate":400000,"roomCharge":800000,"status":"CHECKED_IN","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null}}
HTTP_STATUS:200

=== 4.1.5 check-in #14 (khách đến trễ, checkIn=12-17 <= TODAY < checkOut=12-19 -> 200) ===
{"booking":{"id":14,"room":{"id":8,"name":"Room 204","roomType":"DELUXE","nightlyRate":1000000},"guestName":"Cao Minh Tri","checkInDate":"2026-12-17","checkOutDate":"2026-12-19","nightlyRate":1000000,"roomCharge":2000000,"status":"CHECKED_IN","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null}}
HTTP_STATUS:200

=== 4.1.6 check-in #2 (chưa tới ngày nhận phòng -> 409) ===
{"error":"Check-in is only allowed from checkInDate up to the day before checkOutDate"}
HTTP_STATUS:409

=== 4.1.7 check-in #999 (đơn không tồn tại -> 404) ===
{"error":"Booking not found"}
HTTP_STATUS:404
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Đổi ngày nhận phòng và lịch sử)

Ghi các ca: báo trước từ 7 ngày, báo trước 3–6 ngày, báo trước 0–2 ngày, trùng đơn khác của cùng phòng, đổi lần 3, ngày mới sai, đã qua ngày nhận phòng, xem lịch sử.

```shell
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/5/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-30\"}'
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/6/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-26\"}'
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/2/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-26\"}'
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/7/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-23\"}'
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/9/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-28\"}'
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/7/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-02-30\"}'
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/14/change-date" -H "Content-Type: application/json" -d '{\"newCheckInDate\":\"2026-12-25\"}'
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/bookings/6"
# Kiểm chứng dữ liệu lưu bền vững trong MySQL:
mysql -u root -p -e "USE homenest_db; SELECT * FROM date_change_logs;"
```

```text
=== 4.2.1 change-date #5 (báo trước 9 ngày >= 7 -> phí 0) ===
{"fee":0,"history":[{"id":1,"bookingId":5,"oldCheckInDate":"2026-12-27","newCheckInDate":"2026-12-30","noticeDays":9,"fee":0,"createdAt":"2026-12-18"}],"booking":{"id":5,"room":{"id":3,"name":"Room 103","roomType":"STANDARD","nightlyRate":500000},"guestName":"Do Hai Nam","checkInDate":"2026-12-30","checkOutDate":"2027-01-01","nightlyRate":500000,"roomCharge":1000000,"status":"BOOKED","changeCount":1,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null}}
HTTP_STATUS:200

=== 4.2.2 change-date #6 (báo trước 4 ngày [3-6] -> phí 10% = 165000) ===
{"fee":165000,"history":[{"id":2,"bookingId":6,"oldCheckInDate":"2026-12-22","newCheckInDate":"2026-12-26","noticeDays":4,"fee":165000,"createdAt":"2026-12-18"}],"booking":{"id":6,"room":{"id":4,"name":"Room 104","roomType":"STANDARD","nightlyRate":550000},"guestName":"Vo Lan Chi","checkInDate":"2026-12-26","checkOutDate":"2026-12-29","nightlyRate":550000,"roomCharge":1650000,"status":"BOOKED","changeCount":1,"changeFee":165000,"cancelFee":0,"refundAmount":0,"cancelledDate":null}}
HTTP_STATUS:200

=== 4.2.3 change-date #2 (báo trước 1 ngày [0-2] -> phí 25% = 225000) ===
{"fee":225000,"history":[{"id":3,"bookingId":2,"oldCheckInDate":"2026-12-19","newCheckInDate":"2026-12-26","noticeDays":1,"fee":225000,"createdAt":"2026-12-18"}],"booking":{"id":2,"room":{"id":2,"name":"Room 102","roomType":"STANDARD","nightlyRate":450000},"guestName":"Tran Quoc Bao","checkInDate":"2026-12-26","checkOutDate":"2026-12-28","nightlyRate":450000,"roomCharge":900000,"status":"BOOKED","changeCount":1,"changeFee":225000,"cancelFee":0,"refundAmount":0,"cancelledDate":null}}
HTTP_STATUS:200

=== 4.2.4 change-date #7 trùng đơn #8 của cùng phòng 7 (-> 409) ===
{"error":"Room is already booked by another guest for the new nights"}
HTTP_STATUS:409

=== 4.2.5 change-date #9 đổi lần 3 (changeCount đã là 2 -> 409) ===
{"error":"Maximum date change limit (2) reached"}
HTTP_STATUS:409

=== 4.2.6 change-date #7 ngày mới sai 2026-02-30 (-> 400) ===
{"error":"newCheckInDate is not a valid calendar date"}
HTTP_STATUS:400

=== 4.2.7 change-date #14 đã qua ngày nhận phòng 2026-12-17 < TODAY (-> 409) ===
{"error":"Current check-in date has already passed"}
HTTP_STATUS:409

=== 4.2.8 GET /api/bookings/6 (xem lịch sử đổi ngày) ===
{"booking":{"id":6,"room":{"id":4,"name":"Room 104","roomType":"STANDARD","nightlyRate":550000},"guestName":"Vo Lan Chi","checkInDate":"2026-12-26","checkOutDate":"2026-12-29","nightlyRate":550000,"roomCharge":1650000,"status":"BOOKED","changeCount":1,"changeFee":165000,"cancelFee":0,"refundAmount":0,"cancelledDate":null},"history":[{"id":2,"bookingId":6,"oldCheckInDate":"2026-12-22","newCheckInDate":"2026-12-26","noticeDays":4,"fee":165000,"createdAt":"2026-12-18"}]}
HTTP_STATUS:200

=== Bảng date_change_logs trong MySQL ===
id	booking_id	created_at	fee	new_check_in_date	notice_days	old_check_in_date
1	5	2026-12-18	0	2026-12-30	9	2026-12-27
2	6	2026-12-18	165000	2026-12-26	4	2026-12-22
3	2	2026-12-18	225000	2026-12-26	1	2026-12-19
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Huỷ đặt phòng và báo cáo)

Ghi các ca: huỷ báo trước từ 7 ngày, huỷ báo trước 3–6 ngày, huỷ báo trước 0–2 ngày, đơn 1 đêm bị phạt tối đa 1 đêm, huỷ đơn không ở trạng thái `BOOKED`, gọi API đổi phòng cùng hạng (theo quyết định của bạn), báo cáo một ngày, báo cáo sai tham số.

```shell
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/20/cancel"
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/8/cancel"
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/12/cancel"
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/13/cancel"
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/3/cancel"
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/3/change-room" -H "Content-Type: application/json" -d '{\"newRoomId\":7}'
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/3/change-room" -H "Content-Type: application/json" -d '{\"newRoomId\":1}'
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/reports/daily?date=2026-12-18"
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/reports/daily?date=2026-12-16"
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/reports/daily"
curl.exe -sS -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/reports/daily?date=2026-99-99"
```

```text
=== 4.3.1 cancel #20 (báo trước 9 ngày >= 7 -> phạt 0, hoàn 2.400.000) ===
{"cancelFee":0,"refundAmount":2400000,"booking":{"id":20,"room":{"id":5,"name":"Room 201","roomType":"DELUXE","nightlyRate":800000},"guestName":"To Gia Bao","checkInDate":"2026-12-27","checkOutDate":"2026-12-30","nightlyRate":800000,"roomCharge":2400000,"status":"CANCELLED","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":2400000,"cancelledDate":"2026-12-18"}}
HTTP_STATUS:200

=== 4.3.2 cancel #8 (báo trước 6 ngày [3-6] -> phạt 1 đêm = 900.000, hoàn 900.000) ===
{"cancelFee":900000,"refundAmount":900000,"booking":{"id":8,"room":{"id":7,"name":"Room 203","roomType":"DELUXE","nightlyRate":900000},"guestName":"Bui Thanh Mai","checkInDate":"2026-12-24","checkOutDate":"2026-12-26","nightlyRate":900000,"roomCharge":1800000,"status":"CANCELLED","changeCount":0,"changeFee":0,"cancelFee":900000,"refundAmount":900000,"cancelledDate":"2026-12-18"}}
HTTP_STATUS:200

=== 4.3.3 cancel #12 (báo trước 2 ngày [0-2] -> phạt 2 đêm = 1.000.000, hoàn 500.000) ===
{"cancelFee":1000000,"refundAmount":500000,"booking":{"id":12,"room":{"id":3,"name":"Room 103","roomType":"STANDARD","nightlyRate":500000},"guestName":"Trinh Van Long","checkInDate":"2026-12-20","checkOutDate":"2026-12-23","nightlyRate":500000,"roomCharge":1500000,"status":"CANCELLED","changeCount":0,"changeFee":0,"cancelFee":1000000,"refundAmount":500000,"cancelledDate":"2026-12-18"}}
HTTP_STATUS:200

=== 4.3.4 cancel #13 (đơn 1 đêm, báo trước 1 ngày -> phạt tối đa 1 đêm = 850.000, hoàn 0) ===
{"cancelFee":850000,"refundAmount":0,"booking":{"id":13,"room":{"id":6,"name":"Room 202","roomType":"DELUXE","nightlyRate":850000},"guestName":"Mai Phuong Thao","checkInDate":"2026-12-19","checkOutDate":"2026-12-20","nightlyRate":850000,"roomCharge":850000,"status":"CANCELLED","changeCount":0,"changeFee":0,"cancelFee":850000,"refundAmount":0,"cancelledDate":"2026-12-18"}}
HTTP_STATUS:200

=== 4.3.5 cancel #3 (trạng thái CHECKED_IN != BOOKED -> 409) ===
{"error":"Only BOOKED bookings can be cancelled"}
HTTP_STATUS:409

=== 4.3.6 change-room #3 (cùng hạng DELUXE 5 -> 7, giữ nguyên giá 800k/2.4M & changeCount=0 -> 200) ===
{"previousRoomId":5,"booking":{"id":3,"room":{"id":7,"name":"Room 203","roomType":"DELUXE","nightlyRate":900000},"guestName":"Le Thu Ha","checkInDate":"2026-12-16","checkOutDate":"2026-12-19","nightlyRate":800000,"roomCharge":2400000,"status":"CHECKED_IN","changeCount":0,"changeFee":0,"cancelFee":0,"refundAmount":0,"cancelledDate":null},"newRoomId":7}
HTTP_STATUS:200

=== 4.3.7 change-room #3 (khác hạng DELUXE -> STANDARD phòng 1 -> 409) ===
{"error":"Target room must have the same roomType as the current room"}
HTTP_STATUS:409

=== 4.3.8 báo cáo ngày 2026-12-18 (3/8 = 37.5% -> 38%, tiền phạt huỷ = 0+900k+1000k+850k = 2.750.000) ===
{"date":"2026-12-18","occupiedRooms":3,"totalRooms":8,"occupancyRate":38,"roomRevenue":2200000,"cancellationPenalty":2750000}
HTTP_STATUS:200

=== 4.3.9 báo cáo ngày 2026-12-16 (gồm tiền phạt huỷ đơn #11 = 400.000 và #21 = 0) ===
{"date":"2026-12-16","occupiedRooms":3,"totalRooms":8,"occupancyRate":38,"roomRevenue":2200000,"cancellationPenalty":400000}
HTTP_STATUS:200

=== 4.3.10 báo cáo thiếu tham số date (-> 400) ===
{"error":"date must be a valid YYYY-MM-DD date"}
HTTP_STATUS:400

=== 4.3.11 báo cáo ngày sai 2026-99-99 (-> 400) ===
{"error":"date is not a valid calendar date"}
HTTP_STATUS:400
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `BookingService.java` (dòng 320–322 trong `sample-agent.diff`): `bookingRepository.findByRoomId(booking.getRoom().getId()).stream()...` (thay vì chỉ lọc các đơn có trạng thái giữ phòng `ACTIVE_STATUSES`) | Kiểm tra trùng phòng tính luôn cả đơn `CANCELLED` và `CHECKED_OUT` (trái quy ước mục 3: chỉ `BOOKED` và `CHECKED_IN` giữ phòng). VD với dữ liệu mẫu: đổi đơn `#1` (phòng 1, `12-18` → `12-20`) sang `2026-12-22` (`12-22` → `12-24`) bị chặn trả `409 Conflict` vì trùng đơn `#11` (phòng 1, `12-22` → `12-24`) mặc dù đơn `#11` đã `CANCELLED`. Tương tự đơn `#7` (phòng 7) đổi sang `2026-12-28` bị chặn bởi đơn `#21` đã `CANCELLED`. | Dùng lại hàm `hasConflict(booking.getRoom().getId(), booking.getId(), newCheckInDate, newCheckOutDate)` truy vấn `findByRoomIdAndStatusIn(roomId, ACTIVE_STATUSES)` (`BOOKED`, `CHECKED_IN`) và bỏ phương thức thừa `findByRoomId(...)` trong `BookingRepository`. |
| 2 | `BookingService.java` (dòng 327 trong `sample-agent.diff`): `long noticeDays = ChronoUnit.DAYS.between(oldCheckInDate, today);` | Đảo ngược thứ tự tham số nên `noticeDays = today - oldCheckInDate` luôn ra **số âm** (luôn `< 3`). Mọi đơn đổi ngày dù báo trước ≥ 7 ngày hay 3–6 ngày đều bị áp mức phạt cao nhất 25% và ghi `notice_days` âm vào bảng `date_change_logs`. VD với dữ liệu mẫu: đơn `#5` (nhận phòng `2026-12-27`, `TODAY = 2026-12-18`, báo trước 9 ngày, `roomCharge = 1.000.000`) đáng lẽ miễn phí `0`, nhưng bị tính `noticeDays = -9` và chịu phí 25% = `250.000` (đơn `#6` báo trước 4 ngày bị tính `noticeDays = -4` và chịu phí `412.500` thay vì 10% = `165.000`). | Đổi thứ tự tham số thành `long noticeDays = ChronoUnit.DAYS.between(today, oldCheckInDate);` để tính đúng `oldCheckInDate - TODAY`. |
| 3 | `BookingService.java` (dòng 201 trong `calculateChangeFee` VÀ dòng 332 trong `changeCheckInDate` của `sample-agent.diff`): gọi `booking.setChangeFee(booking.getChangeFee() + fee);` ở cả hai nơi | Mỗi lần đổi ngày có phí, trường `change_fee` của đơn bị cộng **gấp đôi** (2 lần) so với phí thực tế `fee` trả về và lưu trong `date_change_logs`, gây lệch dữ liệu tài chính. VD với dữ liệu mẫu: đơn `#2` (nhận phòng `2026-12-19`, báo trước 1 ngày, `roomCharge = 900.000`) có phí thực tế `fee = 225.000`, nhưng `booking.changeFee` bị cộng 2 lần thành `450.000` (đơn `#6` nếu đã sửa lỗi 2 có `fee = 165.000` sẽ bị cộng thành `330.000`, còn nếu chưa sửa lỗi 2 sẽ bị cộng thành `825.000`). | Giữ `calculateChangeFee` là hàm thuần chỉ tính và trả về `fee`, xóa dòng `booking.setChangeFee(booking.getChangeFee() + fee);` bên trong `calculateChangeFee`, chỉ cộng dồn duy nhất 1 lần trong `changeCheckInDate`. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
=== git log --oneline ===
634e1dd fix: harden validation and polish UI after code review
5417a5b feat: add booking cancellation, same-tier room change, and daily report
1bc9912 feat: add check-in date change with fee calculation and MySQL history
003d58b feat: fix date filter, add minNights filter and booking check-in
74caf4f docs: add project conventions, specification, and implementation plan
a89624c chore: initial starter kit

=== git diff --stat a89624c HEAD ===
 docs/implementation-plan.md                        |  81 +++++
 docs/project-conventions.md                        |  59 ++++
 docs/specification.md                              | 152 +++++++++
 .../com/homenest/controller/BookingController.java |  35 +-
 .../com/homenest/controller/ReportController.java  |  23 ++
 .../java/com/homenest/dto/ChangeDateRequest.java   |   8 +
 .../java/com/homenest/dto/ChangeRoomRequest.java   |   8 +
 .../java/com/homenest/dto/DailyReportResponse.java |  32 ++
 .../homenest/exception/GlobalExceptionHandler.java |   7 +
 .../homenest/model/DateChangeLog.java              |  54 +++
 .../repository/DateChangeLogRepository.java        |   9 +
 .../java/com/homenest/service/BookingService.java  | 213 +++++++++++-
 .../com/homenest/service/BookingServiceTest.java   | 377 +++++++++++++++++++++
 homenest-booking/frontend/src/App.jsx              | 322 +++++++++++++++++-
 homenest-booking/frontend/src/api/bookingsApi.js   |  52 ++-
 homenest-booking/frontend/src/styles.css           |  22 ++
 16 files changed, 1438 insertions(+), 16 deletions(-)

=== git status (sau khi hoàn thiện code trước commit submission.md) ===
On branch main
Your branch is ahead of 'origin/main' by 5 commits.
  (use "git push" to publish your local commits)

nothing to commit, working tree clean

=== npm run build (trong homenest-booking/frontend/) ===
> homenest-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
transforming...
✓ 32 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.42 kB │ gzip:  0.29 kB
dist/assets/index-_CgwAYti.css    1.70 kB │ gzip:  0.68 kB
dist/assets/index-DjKzJN0D.js   153.83 kB │ gzip: 49.06 kB
✓ built in 4.93s

=== Nhận xét phạm vi sửa ===
Không có tệp nào bị sửa ngoài phạm vi: mọi thay đổi chỉ nằm trong tài liệu chuẩn bị (docs/), mã nguồn Backend/Unit Test (homenest-booking/backend/src/), mã nguồn Frontend (homenest-booking/frontend/src/) và phiếu nộp bài (submission.md). Các tệp được bảo vệ (database/init.sql, sample-agent.diff) giữ nguyên 100%, không sửa HOMENEST_TODAY và không commit .env, backend/build/, backend/.gradle/, frontend/node_modules/.
```

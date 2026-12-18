import { useEffect, useState } from "react";
import {
  cancelBooking,
  changeBookingDate,
  changeBookingRoom,
  checkInBooking,
  createBooking,
  fetchBookingDetail,
  fetchBookings,
  fetchDailyReport,
  fetchHealth,
  fetchRooms,
} from "./api/bookingsApi";

const INITIAL_FORM = {
  roomId: "1",
  guestName: "",
  checkInDate: "2026-12-26",
  checkOutDate: "2026-12-27",
};

const STATUS_LABELS = {
  BOOKED: "Đã đặt",
  CHECKED_IN: "Đang ở",
  CHECKED_OUT: "Đã trả phòng",
  CANCELLED: "Đã huỷ",
};

const ROOM_TYPE_LABELS = {
  STANDARD: "Tiêu chuẩn",
  DELUXE: "Cao cấp",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [rooms, setRooms] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", minNights: "", date: "" });
  const [banner, setBanner] = useState(null);
  const [dateChangeTarget, setDateChangeTarget] = useState(null);
  const [newCheckInDate, setNewCheckInDate] = useState("");
  const [roomChangeTarget, setRoomChangeTarget] = useState(null);
  const [newRoomId, setNewRoomId] = useState("");
  const [historyView, setHistoryView] = useState(null);
  const [reportDate, setReportDate] = useState("");
  const [dailyReport, setDailyReport] = useState(null);

  async function loadReport(targetDate = reportDate) {
    if (!targetDate) return;
    try {
      const data = await fetchDailyReport(targetDate);
      setDailyReport(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function refreshList(nextFilters = filters, refreshReportDate = null) {
    try {
      const [healthData, bookingsData] = await Promise.all([fetchHealth(), fetchBookings(nextFilters)]);
      setToday(healthData.today);
      setBookings(bookingsData.bookings);
      const effectiveReportDate = refreshReportDate || reportDate || healthData.today;
      if (effectiveReportDate) {
        const reportData = await fetchDailyReport(effectiveReportDate);
        setDailyReport(reportData);
      }
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    fetchHealth()
      .then((healthData) => {
        setToday(healthData.today);
        setReportDate(healthData.today);
        return Promise.all([fetchBookings(filters), fetchRooms(), fetchDailyReport(healthData.today)]);
      })
      .then(([bookingsData, roomsData, reportData]) => {
        setBookings(bookingsData.bookings);
        setRooms(roomsData.rooms);
        setDailyReport(reportData);
      })
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createBooking({ ...form, roomId: Number(form.roomId) });
      setBanner({ type: "ok", text: `Đã tạo đơn #${data.booking.id}` });
      setForm(INITIAL_FORM);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    try {
      const bookingsData = await fetchBookings(next);
      setBookings(bookingsData.bookings);
      setBanner((prev) => (prev?.type === "err" ? null : prev));
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCheckIn(bookingId) {
    try {
      const data = await checkInBooking(bookingId);
      setBanner({ type: "ok", text: `Đã nhận phòng cho đơn #${data.booking.id}` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openDateChange(booking) {
    setRoomChangeTarget(null);
    setDateChangeTarget(booking);
    setNewCheckInDate(booking.checkInDate);
  }

  async function handleConfirmDateChange(event) {
    event.preventDefault();
    if (!dateChangeTarget) return;
    try {
      const data = await changeBookingDate(dateChangeTarget.id, newCheckInDate);
      setBanner({
        type: "ok",
        text: `Đã đổi ngày đơn #${data.booking.id} sang ${data.booking.checkInDate} → ${data.booking.checkOutDate} (phí lần này: ${money(data.fee)})`,
      });
      setDateChangeTarget(null);
      setHistoryView({ booking: data.booking, history: data.history });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openRoomChange(booking) {
    setDateChangeTarget(null);
    setRoomChangeTarget(booking);
    const sameTierOption = rooms.find(
      (r) => r.roomType === booking.room?.roomType && r.id !== booking.room?.id
    );
    setNewRoomId(sameTierOption ? String(sameTierOption.id) : "");
  }

  async function handleConfirmRoomChange(event) {
    event.preventDefault();
    if (!roomChangeTarget) return;
    try {
      const targetRoomId = newRoomId ? Number(newRoomId) : null;
      const data = await changeBookingRoom(roomChangeTarget.id, targetRoomId);
      setBanner({
        type: "ok",
        text: `Đã đổi phòng đơn #${data.booking.id} sang ${data.booking.room?.name} (giữ nguyên giá phòng & số lần đổi ngày)`,
      });
      setRoomChangeTarget(null);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCancel(booking) {
    try {
      const data = await cancelBooking(booking.id);
      setBanner({
        type: "ok",
        text: `Đã huỷ đơn #${data.booking.id} · Phí huỷ: ${money(data.cancelFee)} · Hoàn tiền: ${money(data.refundAmount)}`,
      });
      if (dateChangeTarget?.id === booking.id) setDateChangeTarget(null);
      if (roomChangeTarget?.id === booking.id) setRoomChangeTarget(null);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewHistory(bookingId) {
    try {
      const data = await fetchBookingDetail(bookingId);
      setHistoryView({ booking: data.booking, history: data.history });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleReportSubmit(event) {
    event.preventDefault();
    await loadReport(reportDate);
  }

  return (
    <div>
      <h1>HomeNest</h1>
      <div className="meta">Quản lý đặt phòng homestay · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Báo cáo theo ngày</h3>
        <form className="inline-form" onSubmit={handleReportSubmit}>
          <label>
            Ngày báo cáo{" "}
            <input
              type="date"
              value={reportDate}
              onChange={(e) => {
                setReportDate(e.target.value);
                loadReport(e.target.value);
              }}
            />
          </label>
          <button type="submit">Xem báo cáo</button>
        </form>
        {dailyReport && (
          <div className="report-grid">
            <div className="stat-box">
              <div className="stat-label">Số phòng có khách</div>
              <div className="stat-value">
                {dailyReport.occupiedRooms} / {dailyReport.totalRooms}
              </div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Công suất</div>
              <div className="stat-value">{dailyReport.occupancyRate}%</div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Doanh thu phòng</div>
              <div className="stat-value">{money(dailyReport.roomRevenue)}</div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Tiền phạt huỷ</div>
              <div className="stat-value">{money(dailyReport.cancellationPenalty)}</div>
            </div>
          </div>
        )}
      </div>

      <div className="card">
        <h3>Tạo đơn đặt phòng</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.roomId} onChange={(e) => setForm({ ...form, roomId: e.target.value })}>
            {rooms.map((room) => (
              <option key={room.id} value={room.id}>
                {room.name} - {ROOM_TYPE_LABELS[room.roomType]} ({money(room.nightlyRate)}/đêm)
              </option>
            ))}
          </select>
          <input
            placeholder="Tên khách"
            value={form.guestName}
            onChange={(e) => setForm({ ...form, guestName: e.target.value })}
          />
          <span />
          <label>
            Nhận phòng <input type="date" value={form.checkInDate} onChange={(e) => setForm({ ...form, checkInDate: e.target.value })} />
          </label>
          <label>
            Trả phòng <input type="date" value={form.checkOutDate} onChange={(e) => setForm({ ...form, checkOutDate: e.target.value })} />
          </label>
          <button type="submit">Tạo đơn</button>
        </form>
      </div>

      {dateChangeTarget && (
        <div className="card">
          <h3>Đổi ngày nhận phòng — Đơn #{dateChangeTarget.id} ({dateChangeTarget.guestName})</h3>
          <div className="meta">
            Kỳ ở hiện tại: {dateChangeTarget.checkInDate} → {dateChangeTarget.checkOutDate} · Đã đổi: {dateChangeTarget.changeCount}/2 lần
          </div>
          <form className="inline-form" onSubmit={handleConfirmDateChange}>
            <label>
              Ngày nhận phòng mới{" "}
              <input
                type="date"
                value={newCheckInDate}
                onChange={(e) => setNewCheckInDate(e.target.value)}
                required
              />
            </label>
            <button type="submit">Xác nhận đổi ngày</button>
            <button type="button" className="secondary" onClick={() => setDateChangeTarget(null)}>
              Đóng
            </button>
          </form>
        </div>
      )}

      {roomChangeTarget && (
        <div className="card">
          <h3>Đổi phòng cùng hạng — Đơn #{roomChangeTarget.id} ({roomChangeTarget.guestName})</h3>
          <div className="meta">
            Phòng hiện tại: {roomChangeTarget.room?.name} ({ROOM_TYPE_LABELS[roomChangeTarget.room?.roomType]}) · Kỳ ở: {roomChangeTarget.checkInDate} → {roomChangeTarget.checkOutDate}
          </div>
          <form className="inline-form" onSubmit={handleConfirmRoomChange}>
            <label>
              Chọn phòng mới{" "}
              <select value={newRoomId} onChange={(e) => setNewRoomId(e.target.value)} required>
                <option value="">-- Chọn phòng --</option>
                {rooms
                  .filter((room) => room.id !== roomChangeTarget.room?.id)
                  .map((room) => (
                    <option key={room.id} value={room.id}>
                      {room.name} - {ROOM_TYPE_LABELS[room.roomType]} ({money(room.nightlyRate)}/đêm)
                    </option>
                  ))}
              </select>
            </label>
            <button type="submit">Xác nhận đổi phòng</button>
            <button type="button" className="secondary" onClick={() => setRoomChangeTarget(null)}>
              Đóng
            </button>
          </form>
        </div>
      )}

      {historyView && (
        <div className="card">
          <div className="card-header">
            <h3>Lịch sử đổi ngày — Đơn #{historyView.booking.id} ({historyView.booking.guestName})</h3>
            <button type="button" className="secondary" onClick={() => setHistoryView(null)}>
              Đóng
            </button>
          </div>
          {historyView.history.length === 0 ? (
            <p className="muted">Chưa có lịch sử đổi ngày được ghi nhận cho đơn này.</p>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Lần</th><th>Ngày nhận cũ</th><th>Ngày nhận mới</th><th>Báo trước</th><th>Phí đổi</th><th>Ngày thực hiện</th>
                </tr>
              </thead>
              <tbody>
                {historyView.history.map((item, idx) => (
                  <tr key={item.id}>
                    <td>{idx + 1}</td>
                    <td>{item.oldCheckInDate}</td>
                    <td>{item.newCheckInDate}</td>
                    <td>{item.noticeDays} ngày</td>
                    <td>{money(item.fee)}</td>
                    <td>{item.createdAt}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <label>
            Số đêm tối thiểu{" "}
            <input
              type="number"
              min="1"
              step="1"
              placeholder="VD: 3"
              value={filters.minNights}
              onChange={(e) => changeFilter("minNights", e.target.value)}
            />
          </label>
          <label>
            Có khách ở đêm <input type="date" value={filters.date} onChange={(e) => changeFilter("date", e.target.value)} />
          </label>
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Phòng</th><th>Khách</th><th>Nhận → Trả</th><th>Tiền phòng</th><th>Phí đổi / Huỷ</th><th>Trạng thái</th><th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((booking) => (
              <tr key={booking.id}>
                <td>{booking.id}</td>
                <td>{booking.room?.name}</td>
                <td>{booking.guestName}</td>
                <td>{booking.checkInDate} → {booking.checkOutDate}</td>
                <td>{money(booking.roomCharge)}</td>
                <td>
                  <div>Đổi: {money(booking.changeFee)}</div>
                  {booking.status === "CANCELLED" && (
                    <div className="sub-note">
                      Huỷ: {money(booking.cancelFee)} · Hoàn: {money(booking.refundAmount)}
                    </div>
                  )}
                </td>
                <td>{STATUS_LABELS[booking.status] || booking.status}</td>
                <td className="actions-cell">
                  {booking.status === "BOOKED" && (
                    <>
                      <button type="button" onClick={() => handleCheckIn(booking.id)}>
                        Nhận phòng
                      </button>
                      <button type="button" className="secondary" onClick={() => openDateChange(booking)}>
                        Đổi ngày
                      </button>
                      <button type="button" className="danger" onClick={() => handleCancel(booking)}>
                        Huỷ đơn
                      </button>
                    </>
                  )}
                  {(booking.status === "BOOKED" || booking.status === "CHECKED_IN") && (
                    <button type="button" className="secondary" onClick={() => openRoomChange(booking)}>
                      Đổi phòng
                    </button>
                  )}
                  <button type="button" className="secondary" onClick={() => handleViewHistory(booking.id)}>
                    Lịch sử ({booking.changeCount || 0})
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}

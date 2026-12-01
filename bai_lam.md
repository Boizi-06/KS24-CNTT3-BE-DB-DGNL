# Bài làm CinemaBox – Database + Backend

Họ tên:
Mã sinh viên:
Lớp:

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [ ] I1  - [ ] I2  - [ ] I3  - [ ] Endpoint GET /api/rooms/{id}
- [ ] F1  - [ ] F2  - [ ] F3  - [ ] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú (nếu có):

## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

- **Cách chọn:** Dùng khoá bi quan cấp dòng (**Pessimistic Write Lock** – `@Lock(LockModeType.PESSIMISTIC_WRITE)` tương đương `SELECT ... FOR UPDATE`) trên bản ghi `Showtime` trong phương thức `@Transactional` của `BookingService.create(...)`, kết hợp ràng buộc `CONSTRAINT ck_showtimes_available_seats CHECK (available_seats >= 0)` ngay trong `schema.sql`.
- **Vì sao chọn cách này:** `SELECT ... FOR UPDATE` tuần tự hoá các giao dịch đặt vé trên **cùng một suất chiếu** (suất chiếu khác vẫn chạy song song bình thường), tránh hoàn toàn tình trạng mất cập nhật (lost update) và tránh từ chối nhầm `409 NOT_ENOUGH_SEATS` khi giao dịch trước đó bị từ chối thanh toán (khác với cách tách 2 transaction giữ ghế trước).
- **Đã kiểm chứng bằng gì:** Kiểm chứng bằng test đa luồng trong `BookingApiTest`: `nhieuLuongDatVeDongThoi_khongBanVuotGhe` (16 luồng đặt đồng thời vào suất 8 ghế -> đúng 8 vé `201`, 8 yêu cầu `409`, `available_seats = 0`) và `dongThoiLanThanhToanLoi_maTraVeVaDuLieuVanDung` (lẫn luồng hợp lệ và luồng vượt hạn mức `402`), cùng test `rangBuocDbChanAvailableSeatsAm` trong `SqlQueriesTest`.

### Cách bạn hoàn tác khi thanh toán lỗi

- Toàn bộ luồng đặt vé trong `BookingService.create(...)` chạy trong một `@Transactional`. Khi `showtime.availableSeats` đã được trừ và flush xuống CSDL, nếu `PaymentGateway.charge(...)` ném `PaymentFailedException` (một `RuntimeException`), Spring tự động **rollback** toàn bộ transaction: số ghế trống của suất chiếu trở về nguyên trạng, không có bản ghi `Booking` nào ở trạng thái `CONFIRMED` được lưu, đồng thời `GlobalExceptionHandler` bắt `PaymentFailedException` và trả về HTTP `402 PAYMENT_FAILED` theo đúng định dạng `ApiError`.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

1. **`SqlQueriesTest`** (`src/test/java/vn/rikkei/cinemabox/SqlQueriesTest.java`):
   - `i1_phimKhoiChieuThang11`: kiểm tra `i1_phim_thang_11.sql` đúng biên ngày tháng 11/2026, đúng tên cột và thứ tự sắp xếp.
   - `i2_suatChieuBuoiToiConGhe`: kiểm tra `i2_suat_buoi_toi.sql` lọc đúng từ 18:00 trở đi, còn ghế, đúng alias `room_name` và thứ tự sắp xếp.
   - `i3_veDaXacNhanKhachGold`: kiểm tra `i3_ve_khach_gold.sql` đúng vé `CONFIRMED` của khách `GOLD`, alias `booking_id` và thứ tự sắp xếp.
   - `f1_bangEmployeesVaRangBuoc`: kiểm tra `f1_employees.sql` tạo bảng, `id` tự tăng, `hired_at` mặc định ngày hiện tại, cho phép `room_id` NULL, và chặn email trùng, `role` sai/NULL, `salary < 4000000`, `room_id` không tồn tại.
   - `f2_soPhimVaSoVeTheoTheLoai`: kiểm tra `f2_ve_theo_the_loai.sql` đủ thể loại, đếm phim không trùng, chỉ tính vé `CONFIRMED`, không NULL.
   - `f3_khachMuaNhieuVe`: kiểm tra `f3_khach_mua_nhieu.sql` lọc khách có tổng vé `CONFIRMED >= 6` và đúng sắp xếp.
   - `rangBuocDbChanAvailableSeatsAm`: kiểm tra ràng buộc `CHECK (available_seats >= 0)` trong CSDL chặn cập nhật ghế âm.
2. **`RoomAndCustomerApiTest`** (`src/test/java/vn/rikkei/cinemabox/RoomAndCustomerApiTest.java`):
   - `xemPhongCoSuatChieu_tra200`, `xemPhongChuaCoSuatChieu_traShowtimeCount0`, `xemPhongKhongTonTai_tra404DungDinhDangChung`: kiểm tra `GET /api/rooms/{id}`.
   - `taoKhachHangHopLeVaXemLai`, `taoKhachHangSaiDuLieu_tra400ValidationFailed`, `taoKhachHangTrungEmail_tra409Conflict`, `danhSachKhachHangPhanTrangVaLoiThamSo`: kiểm tra đầy đủ 3 endpoint của API khách hàng, trim `fullName`, phân trang, mặc định `STANDARD`, lỗi `400`/`404`/`409` và JSON hỏng.
3. **`BookingApiTest`** (`src/test/java/vn/rikkei/cinemabox/BookingApiTest.java`):
   - `datVeThanhCong_giamGiaGold20PhanTramVaTruGhe`: kiểm tra đặt vé hợp lệ, giảm 20% cho khách `GOLD` và trừ đúng số ghế.
   - `datVeLoiValidation_khongTonTai_khongDuGhe`: kiểm tra các lỗi `400 VALIDATION_FAILED`, `404 NOT_FOUND`, `409 NOT_ENOUGH_SEATS`.
   - `thanhToanBiTuChoi_hoanTacDuLieuVaGiuNguyenSoGhe`: kiểm tra thanh toán vượt hạn mức trả `402 PAYMENT_FAILED` và dữ liệu CSDL được hoàn tác hoàn toàn.
   - `huyVeThanhCongTraLaiGhe_vaHuyLaiTra409InvalidState`: kiểm tra `POST /api/bookings/{id}/cancel` trả lại ghế, chuyển `CANCELLED`, huỷ lại trả `409 INVALID_STATE`, id không tồn tại trả `404`.
   - `nhieuLuongDatVeDongThoi_khongBanVuotGhe`: kiểm tra 16 luồng đặt đồng thời vào 1 suất 8 ghế, không bán vượt ghế và không từ chối nhầm.
   - `dongThoiLanThanhToanLoi_maTraVeVaDuLieuVanDung`: kiểm tra đặt đồng thời lẫn các request bị thanh toán từ chối `402`, mọi luồng hợp lệ vẫn đặt thành công và số ghế khớp tổng vé `CONFIRMED`.

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 | Rà soát lỗi sai toàn bộ dự án (SQL và API Room đã làm ở Pha 1) | Chỉ ra lỗi biên ngày `<= '2026-12-01'` ở I1, so sánh `TIMESTAMP` với chuỗi giờ ở I2, sai tên bảng `Booking` ở I3, sai chính tả `'TECHICIAN'` và kiểu `room_id INT` ở F1, sai cột `m.movie_id` ở F2, sai `package`, dùng Lombok không có trong `build.gradle` và ném `ResponseStatusException` ở gói `showtime` | **Giữ và áp dụng sửa toàn bộ**, đã kiểm chứng bằng chạy `SqlQueriesTest` và `RoomAndCustomerApiTest` trên H2 chế độ MySQL đều xanh. |
| 2 | Hoàn thiện API khách hàng (4.2.4) và xử lý lỗi tập trung theo định dạng `ApiError` | Tạo `CreateCustomerRequest` (trim `fullName` trước khi validate), `CustomerResponse`, `CustomerService`, `CustomerController` và bổ sung handler cho `MethodArgumentNotValidException`, `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException`, `ConflictException`, `BadRequestException` | **Giữ**, kiểm chứng bằng `RoomAndCustomerApiTest` (test `fullName` có khoảng trắng, `memberLevel` lạ, `page`/`size` sai, JSON hỏng, trùng email đều trả đúng mã lỗi HTTP và cấu trúc `ApiError`). |
| 3 | Thiết kế API đặt vé đồng thời, hoàn tác khi thanh toán lỗi, API huỷ vé và viết test tự động (4.3) | Dùng `@Lock(LockModeType.PESSIMISTIC_WRITE)` trên `Showtime` và `Booking` trong `@Transactional`, thêm `CHECK (available_seats >= 0)` trong `schema.sql`, viết `BookingApiTest` gồm test rollback thanh toán lỗi và test đa luồng | **Giữ**, đã kiểm chứng bằng `./gradlew test --rerun-tasks` và `./gradlew bootJar` đều thành công; xác minh số ghế còn lại + tổng vé `CONFIRMED` luôn bằng số ghế ban đầu. |

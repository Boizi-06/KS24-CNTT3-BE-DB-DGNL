package vn.rikkei.cinemabox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.rikkei.cinemabox.booking.BookingRepository;
import vn.rikkei.cinemabox.movie.Movie;
import vn.rikkei.cinemabox.movie.MovieRepository;
import vn.rikkei.cinemabox.showtime.Room;
import vn.rikkei.cinemabox.showtime.RoomRepository;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BookingApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ShowtimeRepository showtimeRepository;

    @Autowired
    private MovieRepository movieRepository;

    @Autowired
    private RoomRepository roomRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Showtime createTestShowtime(long price, int availableSeats) {
        Movie movie = movieRepository.findById(1L).orElseThrow();
        Room room = roomRepository.findById(1L).orElseThrow();
        Showtime s = new Showtime();
        s.setMovie(movie);
        s.setRoom(room);
        s.setStartTime(LocalDateTime.of(2026, 12, 20, 20, 0));
        s.setPrice(price);
        s.setAvailableSeats(availableSeats);
        return showtimeRepository.saveAndFlush(s);
    }

    @Test
    void datVeThanhCong_giamGiaGold20PhanTramVaTruGhe() throws Exception {
        Showtime st = createTestShowtime(100_000L, 10);

        // Khách 1 là GOLD: 2 * 100.000 * 80% = 160.000
        String body = """
                { "customerId": 1, "showtimeId": %d, "quantity": 2 }
                """.formatted(st.getId());

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(1))
                .andExpect(jsonPath("$.showtimeId").value(st.getId()))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(160_000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentRef").isNotEmpty());

        Showtime updated = showtimeRepository.findById(st.getId()).orElseThrow();
        assertEquals(8, updated.getAvailableSeats());
    }

    @Test
    void datVeLoiValidation_khongTonTai_khongDuGhe() throws Exception {
        Showtime st = createTestShowtime(100_000L, 2);

        // quantity vượt quá 6 -> 400 VALIDATION_FAILED
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": %d, "quantity": 7 }
                                """.formatted(st.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));

        // Khách không tồn tại -> 404 NOT_FOUND
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 9999, "showtimeId": %d, "quantity": 1 }
                                """.formatted(st.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        // Không đủ ghế -> 409 NOT_ENOUGH_SEATS, số ghế không đổi
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": %d, "quantity": 3 }
                                """.formatted(st.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NOT_ENOUGH_SEATS"));

        assertEquals(2, showtimeRepository.findById(st.getId()).orElseThrow().getAvailableSeats());
    }

    @Test
    void thanhToanBiTuChoi_hoanTacDuLieuVaGiuNguyenSoGhe() throws Exception {
        // Giá 250.000 x 5 vé = 1.250.000 > hạn mức 1.000.000 của FakePaymentGateway -> 402 PAYMENT_FAILED
        Showtime st = createTestShowtime(250_000L, 10);
        long countBefore = bookingRepository.count();

        String body = """
                { "customerId": 2, "showtimeId": %d, "quantity": 5 }
                """.formatted(st.getId());

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value(402))
                .andExpect(jsonPath("$.error").value("PAYMENT_FAILED"));

        // Kiểm chứng hoàn tác: số ghế giữ nguyên 10 và không có bản ghi booking mới nào được lưu
        Showtime after = showtimeRepository.findById(st.getId()).orElseThrow();
        assertEquals(10, after.getAvailableSeats());
        assertEquals(countBefore, bookingRepository.count());
    }

    @Test
    void huyVeThanhCongTraLaiGhe_vaHuyLaiTra409InvalidState() throws Exception {
        Showtime st = createTestShowtime(100_000L, 10);

        MvcResult createRes = mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": %d, "quantity": 3 }
                                """.formatted(st.getId())))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode created = objectMapper.readTree(createRes.getResponse().getContentAsString());
        long bookingId = created.get("id").asLong();
        assertEquals(7, showtimeRepository.findById(st.getId()).orElseThrow().getAvailableSeats());

        // Huỷ vé lần 1 -> 200 CANCELLED, ghế trả lại 10
        mvc.perform(post("/api/bookings/" + bookingId + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(bookingId))
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertEquals(10, showtimeRepository.findById(st.getId()).orElseThrow().getAvailableSeats());

        // Huỷ vé lần 2 -> 409 INVALID_STATE
        mvc.perform(post("/api/bookings/" + bookingId + "/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_STATE"));

        // Huỷ vé không tồn tại -> 404 NOT_FOUND
        mvc.perform(post("/api/bookings/999999/cancel"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void nhieuLuongDatVeDongThoi_khongBanVuotGhe() throws Exception {
        int initialSeats = 8;
        int totalThreads = 16;
        Showtime st = createTestShowtime(100_000L, initialSeats);

        ExecutorService pool = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch ready = new CountDownLatch(totalThreads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger createdCount = new AtomicInteger();
        AtomicInteger notEnoughCount = new AtomicInteger();
        AtomicInteger otherCount = new AtomicInteger();

        List<Future<?>> futures = new ArrayList<>();
        String body = """
                { "customerId": 2, "showtimeId": %d, "quantity": 1 }
                """.formatted(st.getId());

        for (int i = 0; i < totalThreads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    MvcResult res = mvc.perform(post("/api/bookings")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(body))
                            .andReturn();
                    int code = res.getResponse().getStatus();
                    if (code == 201) {
                        createdCount.incrementAndGet();
                    } else if (code == 409) {
                        notEnoughCount.incrementAndGet();
                    } else {
                        otherCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    otherCount.incrementAndGet();
                }
            }));
        }

        ready.await();
        start.countDown();
        for (Future<?> f : futures) {
            f.get();
        }
        pool.shutdown();

        assertEquals(initialSeats, createdCount.get(), "Phải bán đúng bằng số ghế có sẵn");
        assertEquals(totalThreads - initialSeats, notEnoughCount.get(), "Các yêu cầu dư phải trả 409 NOT_ENOUGH_SEATS");
        assertEquals(0, otherCount.get(), "Không được có lỗi khác (500/timeout)");

        Showtime after = showtimeRepository.findById(st.getId()).orElseThrow();
        assertEquals(0, after.getAvailableSeats());

        Integer soldConfirmed = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(quantity), 0) FROM bookings WHERE showtime_id = ? AND status = 'CONFIRMED'",
                Integer.class, st.getId());
        Integer missingPaymentRef = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE showtime_id = ? AND status = 'CONFIRMED' AND payment_ref IS NULL",
                Integer.class, st.getId());

        assertNotNull(soldConfirmed);
        assertEquals(initialSeats, after.getAvailableSeats() + soldConfirmed);
        assertEquals(0, missingPaymentRef);
    }

    @Test
    void dongThoiLanThanhToanLoi_maTraVeVaDuLieuVanDung() throws Exception {
        // 10 ghế, giá 250.000:
        // - 6 luồng hợp lệ (qty=1 -> 250.000 <= 1.000.000) -> tất cả phải 201
        // - 5 luồng thanh toán lỗi (STANDARD, qty=5 -> 1.250.000 > 1.000.000) -> 402 hoặc 409 nếu ghế đã giảm < 5
        int initialSeats = 10;
        Showtime st = createTestShowtime(250_000L, initialSeats);

        int validThreads = 6;
        int failingThreads = 5;
        int totalThreads = validThreads + failingThreads;

        ExecutorService pool = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch ready = new CountDownLatch(totalThreads);
        CountDownLatch start = new CountDownLatch(1);

        AtomicInteger ok201 = new AtomicInteger();
        AtomicInteger payFail402 = new AtomicInteger();
        AtomicInteger seat409 = new AtomicInteger();
        AtomicInteger unexpected = new AtomicInteger();

        List<Future<?>> futures = new ArrayList<>();
        String validBody = """
                { "customerId": 2, "showtimeId": %d, "quantity": 1 }
                """.formatted(st.getId());
        String failingBody = """
                { "customerId": 2, "showtimeId": %d, "quantity": 5 }
                """.formatted(st.getId());

        for (int i = 0; i < totalThreads; i++) {
            final String payload = (i % 2 == 0 && i / 2 < failingThreads) ? failingBody : validBody;
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    MvcResult res = mvc.perform(post("/api/bookings")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(payload))
                            .andReturn();
                    int code = res.getResponse().getStatus();
                    if (code == 201) {
                        ok201.incrementAndGet();
                    } else if (code == 402) {
                        payFail402.incrementAndGet();
                    } else if (code == 409) {
                        seat409.incrementAndGet();
                    } else {
                        unexpected.incrementAndGet();
                    }
                } catch (Exception e) {
                    unexpected.incrementAndGet();
                }
            }));
        }

        ready.await();
        start.countDown();
        for (Future<?> f : futures) {
            f.get();
        }
        pool.shutdown();

        // Tất cả 6 luồng hợp lệ đều phải thành công vì tối đa chỉ bán 6/10 ghế
        assertEquals(validThreads, ok201.get());
        assertEquals(failingThreads, payFail402.get() + seat409.get());
        assertTrue(payFail402.get() >= 1, "Phải có ít nhất một giao dịch bị từ chối thanh toán 402");
        assertEquals(0, unexpected.get());

        Showtime after = showtimeRepository.findById(st.getId()).orElseThrow();
        assertEquals(initialSeats - validThreads, after.getAvailableSeats());

        Integer soldConfirmed = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(quantity), 0) FROM bookings WHERE showtime_id = ? AND status = 'CONFIRMED'",
                Integer.class, st.getId());
        assertEquals(initialSeats, after.getAvailableSeats() + soldConfirmed);
    }
}

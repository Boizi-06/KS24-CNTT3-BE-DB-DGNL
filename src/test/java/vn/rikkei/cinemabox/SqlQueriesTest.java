package vn.rikkei.cinemabox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class SqlQueriesTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String readSql(String relativePath) throws Exception {
        return Files.readString(Path.of(relativePath), StandardCharsets.UTF_8);
    }

    @Test
    void i1_phimKhoiChieuThang11() throws Exception {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(readSql("sql/intern/i1_phim_thang_11.sql"));
        // Trong data.sql: 2026-11-07, 2026-11-14, 2026-11-28 (loại 2026-12-01)
        assertEquals(3, rows.size());
        assertEquals(List.of("TITLE", "GENRE", "RELEASE_DATE"), List.copyOf(rows.get(0).keySet()));
        assertEquals("Chú Mèo Phi Hành Gia", rows.get(0).get("TITLE"));
        assertEquals("Biệt Đội Sấm Sét", rows.get(1).get("TITLE"));
        assertEquals("Ngôi Nhà Trong Sương", rows.get(2).get("TITLE"));
    }

    @Test
    void i2_suatChieuBuoiToiConGhe() throws Exception {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(readSql("sql/intern/i2_suat_buoi_toi.sql"));
        assertEquals(6, rows.size());
        assertEquals(List.of("TITLE", "ROOM_NAME", "START_TIME", "AVAILABLE_SEATS"), List.copyOf(rows.get(0).keySet()));
        assertEquals("Biệt Đội Sấm Sét", rows.get(0).get("TITLE"));
        assertEquals("Phòng IMAX", rows.get(0).get("ROOM_NAME"));
        assertEquals("Hành Tinh Cát Đỏ", rows.get(5).get("TITLE"));
    }

    @Test
    void i3_veDaXacNhanKhachGold() throws Exception {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(readSql("sql/intern/i3_ve_khach_gold.sql"));
        assertEquals(6, rows.size());
        assertEquals(List.of("BOOKING_ID", "FULL_NAME", "TITLE", "TOTAL_AMOUNT"), List.copyOf(rows.get(0).keySet()));
        assertEquals(540000L, ((Number) rows.get(0).get("TOTAL_AMOUNT")).longValue());
        assertEquals(54000L, ((Number) rows.get(5).get("TOTAL_AMOUNT")).longValue());
    }

    @Test
    void f1_bangEmployeesVaRangBuoc() throws Exception {
        jdbcTemplate.execute("DROP TABLE IF EXISTS employees");
        try {
            jdbcTemplate.execute(readSql("sql/fresher/f1_employees.sql"));

            // Chèn hợp lệ: room_id NULL, hired_at mặc định ngày hiện tại
            jdbcTemplate.update(
                    "INSERT INTO employees (full_name, email, role, room_id, salary) VALUES (?, ?, ?, ?, ?)",
                    "Nguyễn Quản Lý", "ql@cinemabox.vn", "MANAGER", null, 12000000L);
            Map<String, Object> emp = jdbcTemplate.queryForMap(
                    "SELECT id, hired_at FROM employees WHERE email = 'ql@cinemabox.vn'");
            assertNotNull(emp.get("ID"));
            assertNotNull(emp.get("HIRED_AT"));

            // Chèn hợp lệ với TECHNICIAN và room_id có thật
            jdbcTemplate.update(
                    "INSERT INTO employees (full_name, email, role, room_id, salary) VALUES (?, ?, ?, ?, ?)",
                    "Trần Kỹ Thuật", "kt@cinemabox.vn", "TECHNICIAN", 1L, 4000000L);

            // Chặn trùng email
            assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                    "INSERT INTO employees (full_name, email, role, room_id, salary) VALUES (?, ?, ?, ?, ?)",
                    "Người Khác", "ql@cinemabox.vn", "CASHIER", 1L, 5000000L));

            // Chặn role sai
            assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                    "INSERT INTO employees (full_name, email, role, room_id, salary) VALUES (?, ?, ?, ?, ?)",
                    "Sai Role", "sairole@cinemabox.vn", "ADMIN", 1L, 5000000L));

            // Chặn role NULL
            assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                    "INSERT INTO employees (full_name, email, role, room_id, salary) VALUES (?, ?, ?, ?, ?)",
                    "Null Role", "nullrole@cinemabox.vn", null, 1L, 5000000L));

            // Chặn salary < 4_000_000
            assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                    "INSERT INTO employees (full_name, email, role, room_id, salary) VALUES (?, ?, ?, ?, ?)",
                    "Lương Thấp", "low@cinemabox.vn", "CASHIER", 1L, 3999999L));

            // Chặn room_id không tồn tại
            assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
                    "INSERT INTO employees (full_name, email, role, room_id, salary) VALUES (?, ?, ?, ?, ?)",
                    "Sai Phòng", "badroom@cinemabox.vn", "CASHIER", 9999L, 5000000L));
        } finally {
            jdbcTemplate.execute("DROP TABLE IF EXISTS employees");
        }
    }

    @Test
    void f2_soPhimVaSoVeTheoTheLoai() throws Exception {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(readSql("sql/fresher/f2_ve_theo_the_loai.sql"));
        assertEquals(5, rows.size());
        assertEquals(List.of("GENRE", "SO_PHIM", "SO_VE"), List.copyOf(rows.get(0).keySet()));
        assertEquals("ACTION", rows.get(0).get("GENRE"));
        assertEquals(4L, ((Number) rows.get(0).get("SO_PHIM")).longValue());
        assertEquals(23L, ((Number) rows.get(0).get("SO_VE")).longValue());
        assertEquals("COMEDY", rows.get(4).get("GENRE"));
        assertEquals(1L, ((Number) rows.get(4).get("SO_PHIM")).longValue());
        assertEquals(1L, ((Number) rows.get(4).get("SO_VE")).longValue());
    }

    @Test
    void f3_khachMuaNhieuVe() throws Exception {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(readSql("sql/fresher/f3_khach_mua_nhieu.sql"));
        assertEquals(3, rows.size());
        assertEquals(List.of("FULL_NAME", "EMAIL", "TONG_VE"), List.copyOf(rows.get(0).keySet()));
        assertEquals("binh.tran@example.com", rows.get(0).get("EMAIL"));
        assertEquals(8L, ((Number) rows.get(0).get("TONG_VE")).longValue());
        assertEquals("duc.hoang@example.com", rows.get(1).get("EMAIL"));
        assertEquals(6L, ((Number) rows.get(1).get("TONG_VE")).longValue());
        assertEquals("ha.vu@example.com", rows.get(2).get("EMAIL"));
        assertEquals(6L, ((Number) rows.get(2).get("TONG_VE")).longValue());
    }

    @Test
    void rangBuocDbChanAvailableSeatsAm() {
        DataIntegrityViolationException ex = assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update("UPDATE showtimes SET available_seats = -1 WHERE id = 1"));
        assertTrue(ex.getMessage() != null && !ex.getMessage().isBlank());
    }
}

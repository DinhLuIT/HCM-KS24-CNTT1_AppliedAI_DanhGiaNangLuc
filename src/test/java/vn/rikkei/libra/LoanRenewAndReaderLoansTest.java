package vn.rikkei.libra;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LoanRenewAndReaderLoansTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long insertBook(String title, String author) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO books (title, author, genre, published_year, total_copies, available_copies) "
                            + "VALUES (?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, title);
            ps.setString(2, author);
            ps.setString(3, "SCIENCE");
            ps.setInt(4, 2022);
            ps.setInt(5, 5);
            ps.setInt(6, 5);
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    private long insertLoan(long bookId, String readerEmail, LocalDate borrowedAt, LocalDate dueDate,
                            LocalDate returnedAt, int renewCount) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO loans (book_id, reader_email, borrowed_at, due_date, returned_at, renew_count) "
                            + "VALUES (?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, bookId);
            ps.setString(2, readerEmail);
            ps.setDate(3, Date.valueOf(borrowedAt));
            ps.setDate(4, Date.valueOf(dueDate));
            if (returnedAt == null) {
                ps.setNull(5, Types.DATE);
            } else {
                ps.setDate(5, Date.valueOf(returnedAt));
            }
            ps.setInt(6, renewCount);
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    @Test
    void renew_happyPath_adds7DaysAndAllowsUpTo2Renewals() throws Exception {
        LocalDate today = LocalDate.now();
        long bookId = insertBook("Sách Gia Hạn", "Tác Giả A");
        LocalDate initialDue = today.plusDays(5);
        long loanId = insertLoan(bookId, "renew.happy@example.com", today.minusDays(9), initialDue, null, 0);

        mvc.perform(post("/api/loans/{id}/renew", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.dueDate").value(initialDue.plusDays(7).toString()))
                .andExpect(jsonPath("$.renewCount").value(1));

        mvc.perform(post("/api/loans/{id}/renew", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.dueDate").value(initialDue.plusDays(14).toString()))
                .andExpect(jsonPath("$.renewCount").value(2));
    }

    @Test
    void renew_dueTodayBoundary_isAllowed() throws Exception {
        LocalDate today = LocalDate.now();
        long bookId = insertBook("Sách Hết Hạn Hôm Nay", "Tác Giả B");
        long loanId = insertLoan(bookId, "duetoday@example.com", today.minusDays(14), today, null, 0);

        mvc.perform(post("/api/loans/{id}/renew", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.dueDate").value(today.plusDays(7).toString()))
                .andExpect(jsonPath("$.renewCount").value(1));
    }

    @Test
    void renew_errorPrecedence_404_alreadyReturned_overdue_renewLimit() throws Exception {
        LocalDate today = LocalDate.now();
        long bookId = insertBook("Sách Kiểm Tra Lỗi", "Tác Giả C");

        long returnedOverdueMaxed = insertLoan(
                bookId, "err@example.com", today.minusDays(30), today.minusDays(10), today.minusDays(2), 2);
        long unreturnedOverdueMaxed = insertLoan(
                bookId, "err@example.com", today.minusDays(20), today.minusDays(1), null, 2);
        long activeMaxed = insertLoan(
                bookId, "err@example.com", today.minusDays(10), today.plusDays(4), null, 2);

        mvc.perform(post("/api/loans/{id}/renew", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        mvc.perform(post("/api/loans/{id}/renew", returnedOverdueMaxed))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("ALREADY_RETURNED"));

        mvc.perform(post("/api/loans/{id}/renew", unreturnedOverdueMaxed))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("OVERDUE"));

        mvc.perform(post("/api/loans/{id}/renew", activeMaxed))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("RENEW_LIMIT"));
    }

    @Test
    void readerLoans_sortedByDueDateAscIdAsc_andCalculatesOverdueDaysAndLateFee() throws Exception {
        LocalDate today = LocalDate.now();
        String email = "reader.metrics@example.com";
        long book1 = insertBook("Sách 1", "Tác Giả 1");
        long book2 = insertBook("Sách 2", "Tác Giả 2");

        // Cố tình chèn không theo thứ tự dueDate để kiểm chứng sắp xếp dueDate ASC, id ASC
        long returnedEarlyId = insertLoan(book1, email, today.minusDays(15), today.minusDays(1), today.minusDays(3), 0);
        long dueTodayActiveId = insertLoan(book2, email, today.minusDays(14), today, null, 1);
        long overdueId = insertLoan(book1, email, today.minusDays(25), today.minusDays(6), null, 0);
        long returnedLateSameDueId1 = insertLoan(book1, email, today.minusDays(20), today.minusDays(6), today.minusDays(2), 1);

        // Sắp xếp kỳ vọng:
        // dueDate = today-6: overdueId (nhỏ id hơn) -> returnedLateSameDueId1 (lớn id hơn)
        // dueDate = today-1: returnedEarlyId
        // dueDate = today:   dueTodayActiveId
        mvc.perform(get("/api/readers/{email}/loans", "  Reader.Metrics@Example.COM "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].id").value(overdueId))
                .andExpect(jsonPath("$[0].status").value("OVERDUE"))
                .andExpect(jsonPath("$[0].overdueDays").value(6))
                .andExpect(jsonPath("$[0].lateFee").value(30000))
                .andExpect(jsonPath("$[1].id").value(returnedLateSameDueId1))
                .andExpect(jsonPath("$[1].status").value("RETURNED"))
                .andExpect(jsonPath("$[1].overdueDays").value(4))
                .andExpect(jsonPath("$[1].lateFee").value(20000))
                .andExpect(jsonPath("$[2].id").value(returnedEarlyId))
                .andExpect(jsonPath("$[2].status").value("RETURNED"))
                .andExpect(jsonPath("$[2].overdueDays").value(0))
                .andExpect(jsonPath("$[2].lateFee").value(0))
                .andExpect(jsonPath("$[3].id").value(dueTodayActiveId))
                .andExpect(jsonPath("$[3].status").value("ACTIVE"))
                .andExpect(jsonPath("$[3].overdueDays").value(0))
                .andExpect(jsonPath("$[3].lateFee").value(0));
    }

    @Test
    void readerLoans_filtersByStatus_andRejectsInvalidStatusWith400() throws Exception {
        LocalDate today = LocalDate.now();
        String email = "reader.filter@example.com";
        long bookId = insertBook("Sách Lọc", "Tác Giả Lọc");

        long overdueId = insertLoan(bookId, email, today.minusDays(20), today.minusDays(3), null, 0);
        long returnedId = insertLoan(bookId, email, today.minusDays(15), today.minusDays(1), today.minusDays(1), 0);
        long activeId = insertLoan(bookId, email, today.minusDays(2), today.plusDays(12), null, 0);

        mvc.perform(get("/api/readers/{email}/loans", email).param("status", " overdue "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(overdueId));

        mvc.perform(get("/api/readers/{email}/loans", email).param("status", "returned"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(returnedId));

        mvc.perform(get("/api/readers/{email}/loans", email).param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(activeId));

        mvc.perform(get("/api/readers/{email}/loans", email).param("status", "   "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        mvc.perform(get("/api/readers/{email}/loans", email).param("status", "INVALID_STATUS"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }

    @Test
    void readerLoans_unknownReader_returnsEmptyArray200() throws Exception {
        mvc.perform(get("/api/readers/{email}/loans", "chua.muon.bao.gio@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }
}

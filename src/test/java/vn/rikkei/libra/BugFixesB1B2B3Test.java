package vn.rikkei.libra;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BugFixesB1B2B3Test {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    private long insertBook(String title, String author, String genre, int totalCopies, int availableCopies) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO books (title, author, genre, published_year, total_copies, available_copies) "
                            + "VALUES (?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, title);
            ps.setString(2, author);
            ps.setString(3, genre);
            ps.setInt(4, 2020);
            ps.setInt(5, totalCopies);
            ps.setInt(6, availableCopies);
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    @Test
    void b1_searchMatchesTitleAndAuthorCaseInsensitively() throws Exception {
        long matchingId = insertBook("Kiến Trúc Sạch", "Trần Minh Khoa", "SCIENCE", 4, 4);
        long otherId = insertBook("Truyện Cổ Tích", "Lê Thảo Vy", "CHILDREN", 2, 2);

        mvc.perform(get("/api/books")
                        .param("keyword", "kiến trúc")
                        .param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", hasItem((int) matchingId)))
                .andExpect(jsonPath("$.content[*].id", not(hasItem((int) otherId))));

        mvc.perform(get("/api/books")
                        .param("keyword", "minh khoa")
                        .param("genre", "science")
                        .param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", hasItem((int) matchingId)))
                .andExpect(jsonPath("$.content[*].id", not(hasItem((int) otherId))));
    }

    @Test
    void b2_borrowSetsDueDateTo14DaysAndDecrementsAvailableCopies() throws Exception {
        long bookId = insertBook("Lập Trình Thực Chiến", "Nguyễn Văn An", "SCIENCE", 3, 2);
        LocalDate today = LocalDate.now();
        String body = """
                {
                  "bookId": %d,
                  "readerEmail": "SinhVien.Test@Example.COM"
                }
                """.formatted(bookId);

        mvc.perform(post("/api/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookId").value(bookId))
                .andExpect(jsonPath("$.readerEmail").value("sinhvien.test@example.com"))
                .andExpect(jsonPath("$.borrowedAt").value(today.toString()))
                .andExpect(jsonPath("$.dueDate").value(today.plusDays(14).toString()));

        mvc.perform(get("/api/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableCopies").value(1));
    }

    @Test
    void b3_returnBookIncrementsAvailableCopiesByOne() throws Exception {
        long bookId = insertBook("Cấu Trúc Dữ Liệu", "Phạm Hoàng Nam", "SCIENCE", 5, 3);
        String borrowBody = """
                {
                  "bookId": %d,
                  "readerEmail": "docgia@example.com"
                }
                """.formatted(bookId);

        MvcResult borrowResult = mvc.perform(post("/api/loans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(borrowBody))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode createdLoan = objectMapper.readTree(borrowResult.getResponse().getContentAsString());
        long loanId = createdLoan.get("id").asLong();

        mvc.perform(get("/api/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableCopies").value(2));

        mvc.perform(post("/api/loans/{id}/return", loanId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(loanId))
                .andExpect(jsonPath("$.returnedAt").value(LocalDate.now().toString()));

        mvc.perform(get("/api/books/{id}", bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableCopies").value(3));
    }
}

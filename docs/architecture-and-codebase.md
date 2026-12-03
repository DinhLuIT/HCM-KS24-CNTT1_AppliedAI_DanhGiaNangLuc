# LibraHub Architecture & Starter Codebase Map

## 1. Directory Structure

```text
librahub/
├── bai_lam.md                  # Exam submission log (AI log, fixed bugs, AI feature writeup)
├── build.gradle                # Spring Boot 3.3.5, Java 17, Gradle build (bootJar -> librahub.jar)
├── .env.example                # Env var template for local manual testing
├── .gitignore                  # Ignores .env, .env.*, build/, .gradle/, .idea/
├── src/
│   ├── main/
│   │   ├── java/vn/rikkei/libra/
│   │   │   ├── LibraHubApplication.java
│   │   │   ├── ai/
│   │   │   │   └── package-info.java          # Empty package reserved for Section 4.3
│   │   │   ├── book/
│   │   │   │   ├── Book.java
│   │   │   │   ├── BookController.java
│   │   │   │   ├── BookRepository.java        # Contains Bug B1
│   │   │   │   ├── BookResponse.java
│   │   │   │   └── BookService.java
│   │   │   ├── common/
│   │   │   │   ├── ApiError.java
│   │   │   │   ├── BadRequestException.java
│   │   │   │   ├── BusinessException.java
│   │   │   │   ├── GlobalExceptionHandler.java
│   │   │   │   ├── PageResponse.java
│   │   │   │   └── ResourceNotFoundException.java
│   │   │   └── loan/
│   │   │       ├── CreateLoanRequest.java
│   │   │       ├── Loan.java
│   │   │       ├── LoanController.java
│   │   │       ├── LoanRepository.java        # Already declares findByReaderEmailOrderByDueDateAscIdAsc
│   │   │       ├── LoanResponse.java
│   │   │       └── LoanService.java           # Contains Bugs B2 and B3
│   │   └── resources/
│   │       ├── application.properties
│   │       ├── schema.sql
│   │       └── data.sql
│   └── test/java/vn/rikkei/libra/
│       └── TuKiemTraTest.java                 # DO NOT MODIFY OR DELETE
```

---

## 2. Database Schema & Sample Data

### `books` Table (`schema.sql`)
| Column | Type | Notes |
|---|---|---|
| `id` | `BIGINT AUTO_INCREMENT PRIMARY KEY` | Starts at 1 |
| `title` | `VARCHAR(200) NOT NULL` | Book title |
| `author` | `VARCHAR(120) NOT NULL` | Author name |
| `genre` | `VARCHAR(20) NOT NULL` | `NOVEL`, `DETECTIVE`, `SCIENCE`, `HISTORY`, `CHILDREN` |
| `published_year` | `INT NOT NULL` | Year published |
| `total_copies` | `INT NOT NULL` | Total inventory |
| `available_copies` | `INT NOT NULL` | Copies currently available (`> 0` means borrowable) |

### `loans` Table (`schema.sql`)
| Column | Type | Notes |
|---|---|---|
| `id` | `BIGINT AUTO_INCREMENT PRIMARY KEY` | Starts at 1 |
| `book_id` | `BIGINT NOT NULL` | FK -> `books(id)` |
| `reader_email` | `VARCHAR(150) NOT NULL` | Stored normalized (trimmed, lowercase in `LoanService.borrow`) |
| `borrowed_at` | `DATE NOT NULL` | Borrow date |
| `due_date` | `DATE NOT NULL` | Due date |
| `returned_at` | `DATE` | `NULL` if not yet returned |
| `renew_count` | `INT NOT NULL DEFAULT 0` | Number of renewals performed |

### `data.sql` Behavior (Important for Testing)
- `data.sql` uses relative dates via `DATEADD(DAY, ..., CURRENT_DATE)`.
- Sample books (IDs 1..8):
  - `1`: *Mắt Biếc* — Nguyễn Nhật Ánh (`NOVEL`, total 5, available 3)
  - `2`: *Sherlock Holmes Toàn Tập* — Arthur Conan Doyle (`DETECTIVE`, total 4, available 2)
  - `3`: *Lược Sử Thời Gian* — Stephen Hawking (`SCIENCE`, total 3, available 3)
  - `4`: *Đại Việt Sử Ký Toàn Thư* — Ngô Sĩ Liên (`HISTORY`, total 2, available 1)
  - `5`: *Dế Mèn Phiêu Lưu Ký* — Tô Hoài (`CHILDREN`, total 6, available 6)
  - `6`: *Án Mạng Trên Chuyến Tàu Tốc Hành* — Agatha Christie (`DETECTIVE`, total 3, available 0)
  - `7`: *Vũ Trụ Trong Vỏ Hạt Dẻ* — Stephen Hawking (`SCIENCE`, total 2, available 2)
  - `8`: *Cho Tôi Xin Một Vé Đi Tuổi Thơ* — Nguyễn Nhật Ánh (`NOVEL`, total 4, available 4)
- Sample loans (IDs 1..4):
  - `1`: book 1, `an.nguyen@example.com`, borrowed `-5d`, due `+9d`, `returned_at=NULL`, `renew_count=0` (ACTIVE)
  - `2`: book 2, `an.nguyen@example.com`, borrowed `-20d`, due `-6d`, `returned_at=NULL`, `renew_count=0` (OVERDUE by 6 days)
  - `3`: book 4, `binh.tran@example.com`, borrowed `-30d`, due `-16d`, returned `-12d`, `renew_count=1` (RETURNED 4 days late)
  - `4`: book 6, `binh.tran@example.com`, borrowed `-3d`, due `+11d`, `returned_at=NULL`, `renew_count=0` (ACTIVE)
- **Warning**: Grading uses a **different dataset** with the same table structure. Production code must never hardcode IDs, row counts, or sample values.

---

## 3. Pre-Existing Helpers & Patterns

- **`GlobalExceptionHandler`**: Already maps:
  - `ResourceNotFoundException` -> `404 NOT_FOUND`
  - `NoResourceFoundException` -> `404 NOT_FOUND`
  - `MethodArgumentNotValidException` -> `400 VALIDATION_FAILED` with `details: [{field, message}]`
  - `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException`, `MissingServletRequestParameterException`, `BadRequestException` -> `400 BAD_REQUEST`
  - `BusinessException` -> `ex.getStatus()` and `ex.getCode()` (use this for `409`, `502 AI_BAD_OUTPUT`, `503 AI_UNAVAILABLE`)
  - `DataIntegrityViolationException` -> `409 CONFLICT`
  - Fallback `Exception` -> `500 INTERNAL_ERROR` (must never be triggered by bad user input or LLM failures!)
- **`BookRepository`**: Already has `findByAvailableCopiesGreaterThanOrderByIdAsc(int min)` — directly usable for loading available books for the LLM prompt!
- **`LoanRepository`**: Already has `findByReaderEmailOrderByDueDateAscIdAsc(String readerEmail)` — directly usable for `GET /api/readers/{email}/loans`! Note: check email normalization (`trim().toLowerCase()`).
- **`LoanResponse.from(Loan)`**: Note that `Loan.book` is `FetchType.LAZY`, so `LoanResponse.from(...)` must be called inside a `@Transactional` boundary (or via a join fetch).

---

## 4. Known Starter Bugs (Section 4.1)

| Bug | File & Location | Root Cause | Expected Behavior |
|---|---|---|---|
| **B1** | `BookRepository.java` lines 13–15 (`search` JPQL) | `b.title like concat('%', :kw, '%')` is case-sensitive and omits `b.author` | Case-insensitive match (`LOWER(...)`) across both `b.title` and `b.author` |
| **B2** | `LoanService.java` line 39 (`borrow`) | Uses `today.plusWeeks(LOAN_DAYS)` (`LOAN_DAYS = 14`), adding 14 weeks (~3.5 months) | `today.plusDays(LOAN_DAYS)` (14 days) |
| **B3** | `LoanService.java` line 51 (`returnBook`) | Uses `book.getAvailableCopies() - 1`, decrementing copies on return | `book.getAvailableCopies() + 1` |

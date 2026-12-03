# Bài làm Applied AI

Họ tên: Lu Nhựt Đình
Mã sinh viên: N24DTCN022
Lớp: HCM-KS24_CNTT1
Repository: https://github.com/DinhLuIT/HCM-KS24-CNTT1_AppliedAI_DanhGiaNangLuc
Công cụ AI đã dùng (ví dụ ChatGPT, Gemini, Claude, Copilot): gemini

## 1. Nhật ký dùng AI (Mục 4.4 – tối thiểu 5 dòng, mỗi dòng đủ 4 cột)

| #   | Bạn hỏi / giao việc gì cho AI | AI trả lời / sinh ra gì (tóm tắt) | Bạn giữ, sửa hay bỏ – vì sao | Bạn kiểm chứng bằng cách nào (lệnh, test, kết quả) |
| --- | ----------------------------- | --------------------------------- | ---------------------------- | -------------------------------------------------- |
| 1   | Yêu cầu AI đọc `exam_appliedAI.pdf` và mã nguồn, tóm tắt lộ trình làm bài và tạo thư mục `docs/` bằng tiếng Anh để nạp ngữ cảnh cho các phiên chat sau. | Giải thích từng mục đề thi, chỉ ra 3 lỗi gốc (B1–B3) và sinh `docs/` (`README.md`, `architecture-and-codebase.md`, `api-and-ai-specs.md`, `exam-workflow-and-log.md`) kèm đề xuất rules/skills/hooks. | Giữ bộ `docs/` và siết thêm các edge case kỹ thuật (`status`, `Retry-After`, cache); bỏ rules/skills/hooks để tự chủ động trao đổi và kiểm soát từng bước với AI thay vì chạy tự động trọn gói. | Đọc đối chiếu `docs/` với `exam_appliedAI.pdf` và mã nguồn gốc; kiểm tra `git status` và quét chuỗi khoá đảm bảo không lộ API key, `TuKiemTraTest.java` còn nguyên. |
| 2   | Yêu cầu AI đọc `docs/` và 4 file book/loan để giải thích luồng xử lý, chỉ rõ vị trí 3 lỗi B1–B3, đề xuất cách sửa tối thiểu và lệnh `curl` tái hiện trước khi sửa code. | Giải thích luồng xử lý, chỉ rõ vị trí B1 (`BookRepository.java:13-15`), B2 (`LoanService.java:39`), B3 (`LoanService.java:51`), đề xuất sửa tối thiểu và bộ lệnh `curl` theo `data.sql`. | Giữ phân tích và phương án sửa; chưa cho sửa file ngay để tự kiểm tra và xác nhận hiện tượng lỗi trước. | Đối chiếu trực tiếp các dòng mã nguồn liên quan và tự kiểm tra xác nhận hiện tượng lỗi trước khi giao AI sửa. |
| 3   | Giao AI sửa tối thiểu B1–B3, viết file test JUnit 5 riêng (không hardcode dữ liệu mẫu, dùng `@Transactional`) và chạy `./gradlew test`. | Sửa `BookRepository.java`, `LoanService.java` và tạo `BugFixesB1B2B3Test.java`. Lần chạy test đầu phát hiện nhầm lẫn khi edit đổi cả dòng `borrow` (`- 1` thành `+ 1`), đã sửa lại dòng 33 và chạy lại. | Giữ bản sửa cuối cùng trong `BookRepository.java`, `LoanService.java` và `BugFixesB1B2B3Test.java`; giữ nguyên `TuKiemTraTest.java`. | Chạy `./gradlew test` đạt 5/5 pass (`BugFixesB1B2B3Test`: 3/3, `TuKiemTraTest`: 2/2) và `git diff src/test/java/vn/rikkei/libra/TuKiemTraTest.java` trống. |
| 4   | Yêu cầu AI đọc Mục 2 `docs/api-and-ai-specs.md` và mã nguồn `loan`/`GlobalExceptionHandler` để đề xuất thiết kế chi tiết cho `POST /api/loans/{id}/renew` và `GET /api/readers/{email}/loans?status=` trước khi viết code. | Đề xuất DTO `ReaderLoanResponse`, tách `ReaderController`, thứ tự kiểm tra lỗi `404 -> ALREADY_RETURNED -> OVERDUE -> RENEW_LIMIT`, biên hết hạn hôm nay, công thức `status`/`overdueDays`/`lateFee` và danh sách test case JUnit 5. | Giữ toàn bộ thiết kế sau khi đối chiếu với đặc tả Mục 4.2 và đồng ý cho AI triển khai kèm tối thiểu 5 test case. | Đối chiếu trực tiếp từng điều kiện (thứ tự 409, biên `dueDate == today`, chuẩn hoá `email` & `status`, `overdueDays * 5000`) với `docs/api-and-ai-specs.md`. |
| 5   | Giao AI cài đặt Mục 4.2 (`renew` và `readers/{email}/loans`), viết 6 test JUnit 5 (`@SpringBootTest`, `@AutoConfigureMockMvc`, `@Transactional`) trong file test riêng và chạy `./gradlew test`. | Tạo `ReaderLoanResponse.java`, `ReaderController.java`, bổ sung `LoanService.java`, `LoanController.java` và viết `LoanRenewAndReaderLoansTest.java` (6 test phủ happy path, hết hạn hôm nay, `404/409/400`, sắp xếp `dueDate ASC, id ASC`, `overdueDays`, `lateFee`, `[]`). | Giữ nguyên code và 6 test JUnit 5 mới; giữ nguyên `TuKiemTraTest.java`. | Chạy `./gradlew test` đạt 11/11 pass (`LoanRenewAndReaderLoansTest`: 6/6, `BugFixesB1B2B3Test`: 3/3, `TuKiemTraTest`: 2/2) và `git diff src/test/java/vn/rikkei/libra/TuKiemTraTest.java` trống. |

## 2. Lỗi đã sửa (Mục 4.1)

| Lỗi | Nguyên nhân (tệp, dòng) | Cách sửa | Test chứng minh |
| --- | ----------------------- | -------- | --------------- |
| B1  | `BookRepository.java` (dòng 13–15): JPQL `search` chỉ lọc `b.title like concat('%', :kw, '%')`, thiếu `b.author` và phân biệt hoa/thường. | Dùng `lower(b.title) like lower(concat('%', :kw, '%')) or lower(b.author) like lower(concat('%', :kw, '%'))`. | `BugFixesB1B2B3Test#b1_searchMatchesTitleAndAuthorCaseInsensitively` (`./gradlew test` pass) |
| B2  | `LoanService.java` (dòng 39): `borrow` gọi `today.plusWeeks(LOAN_DAYS)` (`LOAN_DAYS = 14`) nên cộng thành 14 tuần thay vì 14 ngày. | Đổi thành `today.plusDays(LOAN_DAYS)`. | `BugFixesB1B2B3Test#b2_borrowSetsDueDateTo14DaysAndDecrementsAvailableCopies` (`./gradlew test` pass) |
| B3  | `LoanService.java` (dòng 51): `returnBook` viết `book.getAvailableCopies() - 1` khiến số bản khả dụng bị trừ khi trả sách. | Đổi thành `book.getAvailableCopies() + 1`. | `BugFixesB1B2B3Test#b3_returnBookIncrementsAvailableCopiesByOne` (`./gradlew test` pass) |

## 3. Tính năng AI POST /api/ai/recommendations (Mục 4.3)

### Prompt hệ thống bạn dùng (dán nguyên văn)

### Bạn xử lý thế nào khi mô hình trả sai định dạng, bịa dữ liệu, hoặc dịch vụ lỗi

### Một lần AI (trợ lý lập trình) gợi ý sai và bạn phát hiện ra

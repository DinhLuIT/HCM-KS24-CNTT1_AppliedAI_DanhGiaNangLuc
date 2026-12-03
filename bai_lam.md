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
| 2   |                               |                                   |                              |                                                    |
| 3   |                               |                                   |                              |                                                    |
| 4   |                               |                                   |                              |                                                    |
| 5   |                               |                                   |                              |                                                    |

## 2. Lỗi đã sửa (Mục 4.1)

| Lỗi | Nguyên nhân (tệp, dòng) | Cách sửa | Test chứng minh |
| --- | ----------------------- | -------- | --------------- |
| B1  |                         |          |                 |
| B2  |                         |          |                 |
| B3  |                         |          |                 |

## 3. Tính năng AI POST /api/ai/recommendations (Mục 4.3)

### Prompt hệ thống bạn dùng (dán nguyên văn)

### Bạn xử lý thế nào khi mô hình trả sai định dạng, bịa dữ liệu, hoặc dịch vụ lỗi

### Một lần AI (trợ lý lập trình) gợi ý sai và bạn phát hiện ra

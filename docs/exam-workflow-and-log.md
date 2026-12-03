# Exam Workflow, Git Checkpoints & `bai_lam.md` Guide

## 1. Phase-by-Phase Execution Checklist

### Phase 0: Baseline Check
- Verify environment variables (if testing manually with real Gemini/Groq):
  - Never put keys in tracked files. Put them in `.env` (gitignored) or export in shell / IntelliJ Run Configuration.
- Run baseline tests: `./gradlew test` (must pass `TuKiemTraTest`).

### Phase 1: Tier Intern — Fix Bugs B1, B2, B3 (Section 4.1)
1. Inspect `BookRepository.java` (B1) and `LoanService.java` (B2, B3) and reproduce each bug.
2. Apply minimal fixes:
   - B1: `BookRepository.search(...)` case-insensitive across `title` and `author`.
   - B2: `LoanService.borrow(...)` uses `plusDays(LOAN_DAYS)`.
   - B3: `LoanService.returnBook(...)` increments `availableCopies + 1`.
3. Verify existing endpoints (`TuKiemTraTest` + manual curl/Postman or new unit tests).
4. Record B1, B2, B3 root causes (`file, line`), fixes, and verification proof in `bai_lam.md` Section 2, plus AI log rows in Section 1.
5. Commit and push:
   ```bash
   git add .
   git commit -m "Fix B1, B2, B3 (Intern tier)"
   git push
   ```

### Phase 2: Tier Fresher — Renew & Reader Loans + Tests (Section 4.2)
1. Implement `POST /api/loans/{id}/renew` in `LoanService` & `LoanController`.
2. Implement `GET /api/readers/{email}/loans?status=` with `ReaderLoanResponse` (or DTO), status classification, `overdueDays`, and `lateFee = overdueDays * 5000`.
3. Write >= 3 JUnit 5 `@SpringBootTest` + `@AutoConfigureMockMvc` tests in a new file under `src/test/java/vn/rikkei/libra/`.
4. Run `./gradlew test` and ensure all tests pass.
5. Update `bai_lam.md` AI usage log (Section 1).
6. Commit and push:
   ```bash
   git add .
   git commit -m "Add loan renewal, reader loans lookup, and tests (Fresher tier)"
   git push
   ```

### Phase 3: Tier Junior & Junior+ — AI Book Recommendation Assistant (Section 4.3)
1. Design classes inside `vn.rikkei.libra.ai`:
   - Config properties / `@Value` injection for `llm.base-url`, `llm.api-key`, `llm.model`, `llm.timeout-seconds`
   - Request & response DTOs (`AiRecommendationRequest`, `AiRecommendationResponse`, `AiRecommendationItem`)
   - `LlmClient` using `java.net.http.HttpClient` (supports timeout, 429 `Retry-After` capped at 3s, 4xx/5xx -> `503 AI_UNAVAILABLE`)
   - `AiRecommendationService` (DB available books prompt construction, system/user separation, markdown/JSON extraction, single retry on bad JSON -> `502 AI_BAD_OUTPUT`, DB verification/dedupe/truncation, 10-minute normalized cache)
   - `AiController` (`POST /api/ai/recommendations` with `@Valid`)
2. Write thorough offline MockMvc tests using embedded `com.sun.net.httpserver.HttpServer` covering all Junior (`AI-J1`..`AI-J6`) and Junior+ (`AI-JA1`..`AI-JA4`) scenarios.
3. Run `./gradlew test` and `./gradlew bootJar` (verify `build/libs/librahub.jar` builds cleanly).
4. Complete `bai_lam.md`:
   - Header fields (Full name, Student ID, Class, Repo URL, AI tools used)
   - Section 1: >= 5 truthful, concise AI log rows (all 4 columns filled)
   - Section 2: B1, B2, B3 table completed
   - Section 3: Exact system prompt pasted, explanation of bad-output/hallucination/error handling, and one real AI mistake you caught and corrected.
   - Note any added Gradle dependencies if applicable (none needed!).

---

## 2. Pre-Push Security & Submission Audit

Before every push (and before the 150-minute cutoff):
1. **Verify no leaked API keys**:
   Run the key-prefix scan from Exam Appendix 1 (`git grep` for Gemini/Groq key prefixes) and confirm zero matches. Also verify `git status` does not show `.env` tracked.
2. **Verify `TuKiemTraTest.java` is untouched**:
   ```bash
   git diff src/test/java/vn/rikkei/libra/TuKiemTraTest.java
   ```
   Must be empty.
3. **Verify clean build and tests**:
   ```bash
   ./gradlew clean test bootJar
   ```
4. **Verify GitHub remote** has the latest commit pushed with `build.gradle`, `settings.gradle`, `gradlew`, `gradlew.bat`, `gradle/`, `src/`, and `bai_lam.md` at the repository root.

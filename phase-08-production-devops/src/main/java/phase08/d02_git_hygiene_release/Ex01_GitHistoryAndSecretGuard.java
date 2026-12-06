package phase08.d02_git_hygiene_release;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Git hygiene, chiến lược nhánh và bảo vệ secret trước khi commit.
 * <p>
 * Nguồn: 08-production-devops.md, mục 2 (câu 1–5).
 * Cách làm: điền {@code Q1_*}, {@code Q2_*}, cài đặt {@code StagedDiffSecretScanner.scanUnifiedDiff(String)}
 * và viết giải thích vào các khối {@code ANSWER Q1..Q5}.
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Khi chạy {@code git rebase main} trên nhánh feature có 2 commit, có bao nhiêu commit SHA mới được tạo lại?
 *   Bắt đầu   : điền {@code Q1_REBASED_COMMIT_COUNT_CHANGED} (số nguyên {@code Integer}) và giải thích
 *               tại sao KHÔNG được rebase nhánh công khai đang có người khác cùng pull trong {@code ANSWER Q1}.
 *   Kiểm chứng: chạy {@code q01_rebaseShaPrediction}.
 * <p>
 * Q2 [DỰ ĐOÁN] Theo Semantic Versioning ({@code MAJOR.MINOR.PATCH}), thêm một trường JSON tùy chọn mới vào response API thuộc loại tăng version nào?
 *   Bắt đầu   : điền {@code Q2_BACKWARD_COMPATIBLE_BUMP} ({@code "MAJOR"}, {@code "MINOR"} hoặc {@code "PATCH"}).
 *   Kiểm chứng: chạy {@code q02_semverBumpPrediction}.
 * <p>
 * Q3 [TỰ TRẢ LỜI] So sánh fast-forward merge, merge commit ({@code --no-ff}) và squash merge khi tích hợp PR vào {@code main}.
 *   Kiểm chứng: chạy {@code q03_mergeStrategyCheck} và hoàn thiện {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE] Pre-commit scanner cần bắt những dấu hiệu nào trong staged git diff để ngăn rò rỉ thông tin nhạy cảm?
 *   Bắt đầu   : cài đặt {@code StagedDiffSecretScanner.scanUnifiedDiff(String unifiedDiff)}.
 *   Hợp đồng API:
 *   <ul>
 *     <li>Ném {@link IllegalArgumentException} nếu {@code unifiedDiff == null}.</li>
 *     <li>Chuỗi rỗng trả về {@code List.of()}.</li>
 *     <li>Theo dõi đường dẫn file hiện tại từ dòng {@code +++ b/<path>} (bỏ qua {@code +++ /dev/null}).
 *         Nếu file là {@code .env} hoặc {@code .env.<suffix>} (nhưng CHO PHÉP {@code .env.example},
 *         {@code .env.sample}, {@code .env.template}), ghi nhận một lần cho file đó
 *         {@code new SecretFinding(Rule.ENV_FILE_COMMITTED, currentFile)}.</li>
 *     <li>Với mỗi dòng thêm mới bắt đầu bằng {@code +} (và KHÔNG bắt đầu bằng {@code +++ }):
 *       <ul>
 *         <li>Chứa {@code -----BEGIN } và {@code PRIVATE KEY-----} -> {@code Rule.PRIVATE_KEY_HEADER}.</li>
 *         <li>Khớp pattern AWS Access Key {@code AKIA[0-9A-Z]{16}} -> {@code Rule.AWS_ACCESS_KEY}.</li>
 *         <li>Chứa {@code jdbc:} và ({@code password=} hoặc {@code pwd=}, không phân biệt hoa thường) với giá trị
 *             sau dấu {@code =} (cắt ở {@code &}, {@code ;}, khoảng trắng, nháy) khác rỗng và KHÔNG bắt đầu bằng
 *             {@code ${} hay {@code <} -> {@code Rule.HARDCODED_JDBC_CREDENTIAL}.</li>
 *       </ul>
 *     </li>
 *   </ul>
 *   Kiểm chứng: chạy các test {@code q04_*}.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Nếu một API key đã lỡ commit và push lên repository dùng chung, chỉ tạo commit mới xóa nó có đủ an toàn không?
 *   Kiểm chứng: chạy {@code q05_leakedSecretResponseCheck} và giải thích thứ tự xử lý (revoke trước, rewrite history sau) trong {@code ANSWER Q5}.
 */
public final class Ex01_GitHistoryAndSecretGuard {

    private Ex01_GitHistoryAndSecretGuard() {
    }

    // Q1 — Feature branch có 2 commit, chạy `git rebase main` sẽ viết lại bao nhiêu commit SHA?
    static final Integer Q1_REBASED_COMMIT_COUNT_CHANGED = 2; // SOLUTION-VALUE

    // Q2 — Thêm trường JSON tùy chọn tương thích ngược trong SemVer là "MAJOR", "MINOR" hay "PATCH"?
    static final String Q2_BACKWARD_COMPATIBLE_BUMP = "MINOR"; // SOLUTION-VALUE

    /** Các loại phát hiện secret trong staged unified diff. */
    public enum Rule {
        ENV_FILE_COMMITTED,
        PRIVATE_KEY_HEADER,
        AWS_ACCESS_KEY,
        HARDCODED_JDBC_CREDENTIAL
    }

    /** Kết quả quét secret gắn với đường dẫn file trong diff. */
    public record SecretFinding(Rule rule, String filePath) {
    }

    /** Scanner kiểm tra staged diff trước khi commit. */
    public static final class StagedDiffSecretScanner {

        private static final Pattern AWS_KEY_PATTERN = Pattern.compile("\\bAKIA[0-9A-Z]{16}\\b");
        private static final Pattern JDBC_PASSWORD_PATTERN =
                Pattern.compile("(?i)jdbc:[^\\s\"']*?(?:password|pwd)=([^\\s&;\"']+)");

        private StagedDiffSecretScanner() {
        }

        /**
         * Quét unified diff từ {@code git diff --cached} và trả về danh sách bất biến các {@link SecretFinding}.
         *
         * @throws IllegalArgumentException nếu {@code unifiedDiff == null}
         */
        public static List<SecretFinding> scanUnifiedDiff(String unifiedDiff) {
            // SOLUTION-BEGIN throw Q4
            if (unifiedDiff == null) {
                throw new IllegalArgumentException("unifiedDiff không được null.");
            }
            if (unifiedDiff.isBlank()) {
                return List.of();
            }
            List<SecretFinding> findings = new ArrayList<>();
            String currentFile = "<unknown>";
            boolean envFlaggedForCurrentFile = false;

            for (String line : unifiedDiff.split("\\R")) {
                if (line.startsWith("+++ ")) {
                    String target = line.substring(4).strip();
                    currentFile = target.startsWith("b/") ? target.substring(2) : target;
                    envFlaggedForCurrentFile = false;
                    if (!"/dev/null".equals(currentFile) && isDisallowedEnvFile(currentFile)) {
                        findings.add(new SecretFinding(Rule.ENV_FILE_COMMITTED, currentFile));
                        envFlaggedForCurrentFile = true;
                    }
                    continue;
                }
                if (!line.startsWith("+") || line.startsWith("+++")) {
                    continue;
                }
                String added = line.substring(1);
                if (added.contains("-----BEGIN ") && added.contains("PRIVATE KEY-----")) {
                    findings.add(new SecretFinding(Rule.PRIVATE_KEY_HEADER, currentFile));
                }
                if (AWS_KEY_PATTERN.matcher(added).find()) {
                    findings.add(new SecretFinding(Rule.AWS_ACCESS_KEY, currentFile));
                }
                var jdbcMatcher = JDBC_PASSWORD_PATTERN.matcher(added);
                if (jdbcMatcher.find()) {
                    String value = jdbcMatcher.group(1).strip();
                    if (!value.isEmpty() && !value.startsWith("${") && !value.startsWith("<")) {
                        findings.add(new SecretFinding(Rule.HARDCODED_JDBC_CREDENTIAL, currentFile));
                    }
                }
                if (!envFlaggedForCurrentFile && isDisallowedEnvFile(currentFile)) {
                    findings.add(new SecretFinding(Rule.ENV_FILE_COMMITTED, currentFile));
                    envFlaggedForCurrentFile = true;
                }
            }
            return List.copyOf(findings);
            // SOLUTION-END
        }

        private static boolean isDisallowedEnvFile(String path) {
            int slash = path.lastIndexOf('/');
            String name = slash >= 0 ? path.substring(slash + 1) : path;
            if (".env".equals(name)) {
                return true;
            }
            if (!name.startsWith(".env.")) {
                return false;
            }
            return !".env.example".equals(name)
                    && !".env.sample".equals(name)
                    && !".env.template".equals(name);
        }
    }

    /** Kiểm tra chiến lược tích hợp hợp lệ cho nhánh chia sẻ. */
    static boolean isLinearHistoryWithoutForcePushOnMain(String strategy) {
        // SOLUTION-BEGIN throw Q3
        return "ff-only".equals(strategy) || "squash".equals(strategy);
        // SOLUTION-END
    }

    /** Kiểm tra thứ tự xử lý khi secret đã bị push lên remote. */
    static boolean isSafeLeakedSecretResponse(boolean revokedSecretFirst, boolean deletedOnlyInNewCommit) {
        // SOLUTION-BEGIN throw Q5
        return revokedSecretFirst && !deletedOnlyInNewCommit;
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * git rebase main tạo lại toàn bộ 2 commit trên nền commit mới của main nên cả 2 commit đều đổi SHA.
 * Không bao giờ rebase nhánh công khai (như main hoặc release) vì lịch sử bị viết lại khiến
 * đồng đội đã pull trước đó bị lệch cây commit và phải force-push nguy hiểm.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Thêm trường JSON tùy chọn hoặc API mới tương thích ngược là MINOR (0 -> 1 ở vị trí thứ hai).
 * MAJOR chỉ tăng khi có breaking change; PATCH chỉ tăng khi sửa lỗi tương thích ngược.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Fast-forward (--ff-only) giữ lịch sử tuyến tính nhưng yêu cầu nhánh đã rebase lên đầu main.
 * Merge commit (--no-ff) giữ nguyên ranh giới nhóm commit của một feature nhưng lịch sử rẽ nhánh.
 * Squash merge gom toàn bộ commit trung gian của PR thành một commit sạch trên main.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Chỉ tạo commit mới xóa secret là KHÔNG đủ an toàn vì blob cũ vẫn tồn tại vĩnh viễn trong lịch sử Git
 * và các bản clone/CI cache. Phải revoke/rotate secret ngay lập tức trên hệ thống đích trước,
 * sau đó mới xóa lịch sử bằng git filter-repo và force-push có kiểm soát.
 * SOLUTION-END
 */

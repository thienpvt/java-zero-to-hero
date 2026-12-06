package phase08.d04_dockerfile_security;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Dockerfile an toàn, multi-stage build, {@code PID 1} exec form và tối ưu layer cache.
 * <p>
 * Nguồn: 08-production-devops.md, mục 4 (câu 1–5).
 * Cách làm: điền {@code Q1_*}, {@code Q2_*}, cài đặt {@code DockerfileLinter.lint(String)}
 * và hoàn thiện các khối {@code ANSWER Q1..Q5}.
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Khi dùng shell form {@code ENTRYPOINT java -jar app.jar}, tiến trình {@code java} có giữ {@code PID 1} và chắc chắn nhận được {@code SIGTERM} trực tiếp không?
 *   Bắt đầu   : điền {@code Q1_SHELL_FORM_PID1_RECEIVES_SIGTERM} ({@code Boolean}).
 *   Kiểm chứng: chạy {@code q01_shellFormPid1Prediction} và giải thích cơ chế {@code /bin/sh -c} trong {@code ANSWER Q1}.
 * <p>
 * Q2 [DỰ ĐOÁN] Đặt {@code COPY src/ src/} trước bước tải dependency Maven ảnh hưởng thế nào tới cache khi sửa một dòng Java?
 *   Bắt đầu   : điền {@code Q2_SOURCE_BEFORE_POM_INVALIDATES_DEP_CACHE} ({@code Boolean}).
 *   Kiểm chứng: chạy {@code q02_layerCacheOrderPrediction} và giải thích trong {@code ANSWER Q2}.
 * <p>
 * Q3 [TỰ TRẢ LỜI] Multi-stage build mang lại lợi ích gì về kích thước image và bề mặt tấn công (attack surface)?
 *   Kiểm chứng: chạy {@code q03_multiStageRuntimeCheck} và viết câu trả lời vào {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE] Những lỗi phổ biến nào trong {@code Dockerfile} cần bị chặn tự động trước khi đẩy image lên registry?
 *   Bắt đầu   : cài đặt {@code DockerfileLinter.lint(String dockerfileContent)}.
 *   Hợp đồng API:
 *   <ul>
 *     <li>Ném {@link IllegalArgumentException} nếu {@code dockerfileContent == null || dockerfileContent.isBlank()}.</li>
 *     <li>Bỏ qua dòng trống và comment ({@code #}). Gộp các dòng nối tiếp kết thúc bằng {@code \}.</li>
 *     <li>Kiểm tra toàn file theo thứ tự dòng:
 *       <ul>
 *         <li>{@code FROM <image> [AS <alias>]}: bỏ qua {@code scratch}; nếu {@code <image>} không chứa {@code @sha256:}
 *             và (không có dấu {@code :} sau phần registry/path hoặc kết thúc bằng {@code :latest}),
 *             thêm {@code new LintFinding(Rule.LATEST_BASE_IMAGE, lineNumber)}.</li>
 *         <li>{@code ADD <src> <dst>}: nếu {@code <src>} bắt đầu bằng {@code http://} hoặc {@code https://},
 *             thêm {@code new LintFinding(Rule.ADD_REMOTE_URL, lineNumber)}.</li>
 *         <li>{@code ARG <k>[=<v>]} hoặc {@code ENV <k>=<v>}: nếu tên biến (không phân biệt hoa thường)
 *             chứa bất kỳ từ khóa nào trong {@code PASSWORD}, {@code SECRET}, {@code TOKEN}, {@code API_KEY},
 *             {@code PRIVATE_KEY}, thêm {@code new LintFinding(Rule.SECRET_IN_ARG_OR_ENV, lineNumber)}.</li>
 *         <li>Trong <strong>stage cuối cùng</strong> (từ {@code FROM} cuối cùng đến hết file):
 *             mỗi {@code ENTRYPOINT} hoặc {@code CMD} có đối số không bắt đầu bằng {@code [}
 *             thêm {@code new LintFinding(Rule.SHELL_FORM_ENTRYPOINT_OR_CMD, lineNumber)}.</li>
 *       </ul>
 *     </li>
 *     <li>Sau khi duyệt xong toàn bộ stage cuối cùng, nếu stage cuối cùng không có bất kỳ lệnh {@code USER} nào
 *         với giá trị khác {@code "root"} và khác {@code "0"} (kể cả {@code "0:0"}), thêm
 *         {@code new LintFinding(Rule.MISSING_NON_ROOT_USER, lastFromLineNumber)}.</li>
 *   </ul>
 *   Kiểm chứng: chạy các test {@code q04_*}.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Vì sao chạy JVM bằng {@code USER root} trong container vẫn nguy hiểm dù đã cô lập container?
 *   Kiểm chứng: chạy {@code q05_nonRootSecurityCheck} và hoàn thiện {@code ANSWER Q5}.
 */
public final class Ex01_DockerfileBestPractices {

    private Ex01_DockerfileBestPractices() {
    }

    // Q1 — Shell form `ENTRYPOINT java -jar app.jar` có đưa tiến trình java lên PID 1 nhận SIGTERM trực tiếp không?
    static final Boolean Q1_SHELL_FORM_PID1_RECEIVES_SIGTERM = false; // SOLUTION-VALUE

    // Q2 — Đặt COPY src/ trước bước tải dependency Maven có làm mất cache dependency khi sửa 1 dòng Java không?
    static final Boolean Q2_SOURCE_BEFORE_POM_INVALIDATES_DEP_CACHE = true; // SOLUTION-VALUE

    /** Quy tắc linter bảo mật và vận hành cho Dockerfile. */
    public enum Rule {
        LATEST_BASE_IMAGE,
        ADD_REMOTE_URL,
        SECRET_IN_ARG_OR_ENV,
        SHELL_FORM_ENTRYPOINT_OR_CMD,
        MISSING_NON_ROOT_USER
    }

    /** Phát hiện lỗi gắn với số dòng (1-based) của lệnh vi phạm. */
    public record LintFinding(Rule rule, int lineNumber) {
    }

    /** Linter tĩnh cho {@code Dockerfile}. */
    public static final class DockerfileLinter {

        private static final Set<String> SECRET_KEY_TOKENS =
                Set.of("PASSWORD", "SECRET", "TOKEN", "API_KEY", "PRIVATE_KEY");

        private DockerfileLinter() {
        }

        public static List<LintFinding> lint(String dockerfileContent) {
            // SOLUTION-BEGIN throw Q4
            if (dockerfileContent == null || dockerfileContent.isBlank()) {
                throw new IllegalArgumentException("dockerfileContent không được null hoặc rỗng.");
            }
            List<LogicalLine> lines = parseLogicalLines(dockerfileContent);
            int lastFromIndex = -1;
            int lastFromLineNumber = 1;
            for (int i = 0; i < lines.size(); i++) {
                String upper = lines.get(i).text().toUpperCase(Locale.ROOT);
                if (upper.startsWith("FROM ") || "FROM".equals(upper)) {
                    lastFromIndex = i;
                    lastFromLineNumber = lines.get(i).lineNumber();
                }
            }

            List<LintFinding> findings = new ArrayList<>();
            boolean hasNonRootUserInLastStage = false;

            for (int i = 0; i < lines.size(); i++) {
                LogicalLine logical = lines.get(i);
                String text = logical.text();
                String[] parts = text.split("\\s+", 2);
                String instruction = parts[0].toUpperCase(Locale.ROOT);
                String args = parts.length > 1 ? parts[1].strip() : "";

                switch (instruction) {
                    case "FROM" -> {
                        String imageRef = args.split("\\s+")[0];
                        if (!"scratch".equalsIgnoreCase(imageRef) && isUnpinnedOrLatest(imageRef)) {
                            findings.add(new LintFinding(Rule.LATEST_BASE_IMAGE, logical.lineNumber()));
                        }
                    }
                    case "ADD" -> {
                        String src = args.split("\\s+")[0].toLowerCase(Locale.ROOT);
                        if (src.startsWith("http://") || src.startsWith("https://")) {
                            findings.add(new LintFinding(Rule.ADD_REMOTE_URL, logical.lineNumber()));
                        }
                    }
                    case "ARG", "ENV" -> {
                        if (containsSecretKey(args)) {
                            findings.add(new LintFinding(Rule.SECRET_IN_ARG_OR_ENV, logical.lineNumber()));
                        }
                    }
                    case "ENTRYPOINT", "CMD" -> {
                        if (i >= lastFromIndex && !args.startsWith("[")) {
                            findings.add(new LintFinding(Rule.SHELL_FORM_ENTRYPOINT_OR_CMD, logical.lineNumber()));
                        }
                    }
                    case "USER" -> {
                        if (i >= lastFromIndex && isNonRootUser(args)) {
                            hasNonRootUserInLastStage = true;
                        }
                    }
                    default -> {
                    }
                }
            }

            if (!hasNonRootUserInLastStage) {
                findings.add(new LintFinding(Rule.MISSING_NON_ROOT_USER, lastFromLineNumber));
            }
            return List.copyOf(findings);
            // SOLUTION-END
        }

        private record LogicalLine(int lineNumber, String text) {
        }

        private static List<LogicalLine> parseLogicalLines(String content) {
            String[] raw = content.split("\\R");
            List<LogicalLine> result = new ArrayList<>();
            StringBuilder current = new StringBuilder();
            int startLine = -1;
            for (int i = 0; i < raw.length; i++) {
                String stripped = raw[i].strip();
                if (current.isEmpty()) {
                    if (stripped.isEmpty() || stripped.startsWith("#")) {
                        continue;
                    }
                    startLine = i + 1;
                }
                if (stripped.endsWith("\\")) {
                    current.append(stripped, 0, stripped.length() - 1).append(' ');
                } else {
                    current.append(stripped);
                    String joined = current.toString().strip();
                    if (!joined.isEmpty()) {
                        result.add(new LogicalLine(startLine, joined));
                    }
                    current.setLength(0);
                }
            }
            if (!current.isEmpty()) {
                result.add(new LogicalLine(startLine, current.toString().strip()));
            }
            return result;
        }

        private static boolean isUnpinnedOrLatest(String imageRef) {
            if (imageRef.contains("@sha256:")) {
                return false;
            }
            int lastSlash = imageRef.lastIndexOf('/');
            int colon = imageRef.indexOf(':', lastSlash + 1);
            if (colon < 0) {
                return true;
            }
            String tag = imageRef.substring(colon + 1);
            return tag.isEmpty() || "latest".equalsIgnoreCase(tag);
        }

        private static boolean containsSecretKey(String args) {
            String[] tokens = args.split("\\s+");
            for (String token : tokens) {
                int eq = token.indexOf('=');
                String key = (eq >= 0 ? token.substring(0, eq) : token).toUpperCase(Locale.ROOT);
                for (String secretToken : SECRET_KEY_TOKENS) {
                    if (key.contains(secretToken)) {
                        return true;
                    }
                }
                if (eq < 0) {
                    // Dạng "ENV KEY VALUE" chỉ cần kiểm tra token đầu tiên
                    break;
                }
            }
            return false;
        }

        private static boolean isNonRootUser(String userSpec) {
            if (userSpec.isEmpty()) {
                return false;
            }
            String primary = userSpec.split(":", 2)[0].strip();
            return !"root".equalsIgnoreCase(primary) && !"0".equals(primary);
        }
    }

    /** Kiểm tra cấu hình multi-stage chuẩn không giữ JDK/build tools trong runtime. */
    static boolean isMinimalRuntimeImage(String runtimeImageRef) {
        // SOLUTION-BEGIN throw Q3
        return runtimeImageRef != null && (runtimeImageRef.contains("-jre") || runtimeImageRef.contains("distroless"));
        // SOLUTION-END
    }

    /** Kiểm tra container có chạy dưới tài khoản không phải root. */
    static boolean runsAsUnprivilegedUser(String userDirective) {
        // SOLUTION-BEGIN throw Q5
        if (userDirective == null || userDirective.isBlank()) {
            return false;
        }
        String uid = userDirective.strip().split(":", 2)[0];
        return !"root".equalsIgnoreCase(uid) && !"0".equals(uid);
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Không. Shell form tạo tiến trình /bin/sh -c làm PID 1 và java trở thành tiến trình con.
 * /bin/sh thường không chuyển tiếp SIGTERM xuống java, khiến container treo hết thời gian chờ
 * rồi bị SIGKILL (exit 137) mà không kịp chạy graceful shutdown. Phải dùng exec form ["java", ...].
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Có. Docker cache từng layer tuần tự: khi COPY src/ thay đổi ở mỗi lần sửa code Java,
 * mọi layer phía sau (bao gồm bước tải dependency Maven) đều bị vô hiệu hóa cache và phải tải lại.
 * Phải COPY pom.xml và chạy dependency:go-offline trước rồi mới COPY src/.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * Multi-stage tách riêng image JDK nặng nề (chứa compiler, Maven, source code) khỏi image runtime
 * chỉ có JRE và file JAR, giúp giảm mạnh dung lượng image và loại bỏ công cụ tấn công (curl, shell, javac)
 * khỏi container production.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Nếu ứng dụng bị lỗ hổng thực thi mã hoặc ghi file, chạy bằng USER root (UID 0) tăng nguy cơ leo thang
 * đặc quyền khi container escape hoặc ghi đè dữ liệu nhạy cảm trên volume mount từ host.
 * SOLUTION-END
 */

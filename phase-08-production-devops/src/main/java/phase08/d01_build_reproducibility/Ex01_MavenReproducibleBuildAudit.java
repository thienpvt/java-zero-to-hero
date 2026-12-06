package phase08.d01_build_reproducibility;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

/**
 * Maven / Gradle và tính lặp lại của bản build — vòng đời, xung đột dependency và kiểm toán {@code pom.xml}.
 * <p>
 * Nguồn: 08-production-devops.md, mục 1 (câu 1–5).
 * Cách làm: điền các hằng số dự đoán {@code Q1_*}, {@code Q2_*}, cài đặt {@code PomReproducibilityAuditor.audit(String)}
 * và viết câu trả lời vào các khối {@code ANSWER Q1..Q5}.
 *
 * <p>
 * Q1 [DỰ ĐOÁN] Thứ tự các pha chính trong {@code default} lifecycle của Maven khi chạy {@code mvn verify} là gì?
 *   Bắt đầu   : điền {@code Q1_VERIFY_LIFECYCLE_PHASES} (dạng chuỗi ngăn bởi {@code " -> "}, gồm 5 pha chính:
 *               {@code validate}, {@code compile}, {@code test}, {@code package}, {@code verify}).
 *   Kiểm chứng: chạy {@code q01_mavenVerifyLifecyclePrediction}.
 *   Hoàn thành khi: dự đoán đúng thứ tự 5 pha chuẩn và hoàn thiện {@code ANSWER Q1}.
 * <p>
 * Q2 [DỰ ĐOÁN] Trong cây phụ thuộc có hai đường dẫn tới cùng một thư viện ở độ sâu khác nhau, Maven chọn phiên bản nào?
 *   Bắt đầu   : xét đồ thị: {@code root -> lib-b:1.0 -> shared-core:2.0.0} (độ sâu 2) và
 *               {@code root -> shared-core:1.5.0} (độ sâu 1). Điền {@code Q2_RESOLVED_SHARED_CORE_VERSION}.
 *   Kiểm chứng: chạy {@code q02_nearestDependencyWinsPrediction}.
 *   Hoàn thành khi: dự đoán đúng version Maven chọn và giải thích quy tắc "nearest definition wins" trong {@code ANSWER Q2}.
 * <p>
 * Q3 [TỰ TRẢ LỜI] {@code dependencyManagement} khác {@code dependencies} ở điểm nào trong multi-module Maven POM?
 *   Kiểm chứng: chạy {@code q03_dependencyManagementContractCheck} để đối chiếu hành vi mô phỏng POM và viết {@code ANSWER Q3}.
 * <p>
 * Q4 [CODE] Những dấu hiệu nào trong {@code pom.xml} phá vỡ tính lặp lại (reproducibility) của bản build?
 *   Bắt đầu   : cài đặt {@code PomReproducibilityAuditor.audit(String pomXml)} bằng DOM XML parser chuẩn JDK
 *               ({@link DocumentBuilderFactory}, bật {@link XMLConstants#FEATURE_SECURE_PROCESSING} và cấm DOCTYPE để chặn XXE).
 *   Quy tắc kiểm toán (trả về {@code List<AuditFinding>} theo đúng thứ tự kiểm tra dưới đây):
 *   <ul>
 *     <li>Ném {@link IllegalArgumentException} nếu {@code pomXml == null || pomXml.isBlank()} hoặc XML không hợp lệ.</li>
 *     <li>Kiểm tra {@code <properties>/<maven.compiler.release>}: nếu thiếu hoặc rỗng (và cũng không có cả
 *         {@code maven.compiler.source} lẫn {@code maven.compiler.target}), thêm
 *         {@code new AuditFinding(Rule.MISSING_COMPILER_RELEASE, "project")}.</li>
 *     <li>Duyệt mọi {@code <dependency>} trực tiếp dưới {@code <project>/<dependencies>} theo thứ tự xuất hiện:
 *       <ul>
 *         <li>Lấy {@code coords = groupId + ":" + artifactId} (trim, mặc định {@code "?"} nếu thiếu).</li>
 *         <li>Nếu {@code <scope>} là {@code "system"} (không phân biệt hoa thường), thêm
 *             {@code new AuditFinding(Rule.SYSTEM_SCOPE, coords)}.</li>
 *         <li>Nếu {@code <version>} có giá trị (khác null/blank) và bằng {@code "LATEST"}, {@code "RELEASE"}
 *             (không phân biệt hoa thường) hoặc chứa dấu range {@code "["} hay {@code "("} hay {@code ","},
 *             thêm {@code new AuditFinding(Rule.UNPINNED_VERSION, coords)}.</li>
 *         <li>Nếu {@code <version>} chứa {@code "-SNAPSHOT"} (không phân biệt hoa thường), thêm
 *             {@code new AuditFinding(Rule.SNAPSHOT_DEPENDENCY, coords)}.</li>
 *       </ul>
 *     </li>
 *   </ul>
 *   Kiểm chứng: chạy các test {@code q04_*}.
 *   Hoàn thành khi: test phát hiện đầy đủ vi phạm, chặn được XXE và trả danh sách bất biến cho POM sạch.
 * <p>
 * Q5 [TỰ TRẢ LỜI] Vì sao build lại cùng một commit sau 6 tháng có thể ra artifact khác hành vi nếu không dùng Wrapper và không pin version?
 *   Kiểm chứng: viết đầy đủ ý trong khối {@code ANSWER Q5} và chạy {@code q05_reproducibleBuildChecklistCheck}.
 */
public final class Ex01_MavenReproducibleBuildAudit {

    private Ex01_MavenReproducibleBuildAudit() {
    }

    // Q1 — Thứ tự 5 pha chính trong default lifecycle khi chạy `mvn verify` (ngăn bởi " -> ")
    static final String Q1_VERIFY_LIFECYCLE_PHASES = "validate -> compile -> test -> package -> verify"; // SOLUTION-VALUE

    // Q2 — root -> lib-b:1.0 -> shared-core:2.0.0 và root -> shared-core:1.5.0: Maven chọn version nào?
    static final String Q2_RESOLVED_SHARED_CORE_VERSION = "1.5.0"; // SOLUTION-VALUE

    /** Các loại vi phạm tính lặp lại của {@code pom.xml}. */
    public enum Rule {
        MISSING_COMPILER_RELEASE,
        SYSTEM_SCOPE,
        UNPINNED_VERSION,
        SNAPSHOT_DEPENDENCY
    }

    /** Một phát hiện lỗi reproducibility kèm tọa độ đối tượng. */
    public record AuditFinding(Rule rule, String target) {
    }

    /** Bộ kiểm toán {@code pom.xml} dùng DOM XML parser an toàn (chống XXE). */
    public static final class PomReproducibilityAuditor {

        private PomReproducibilityAuditor() {
        }

        /**
         * Phân tích nội dung {@code pom.xml} và trả về danh sách bất biến các {@link AuditFinding}.
         *
         * @throws IllegalArgumentException nếu {@code pomXml} null/blank hoặc không parse được thành XML hợp lệ
         */
        public static List<AuditFinding> audit(String pomXml) {
            // SOLUTION-BEGIN throw Q4
            if (pomXml == null || pomXml.isBlank()) {
                throw new IllegalArgumentException("pomXml không được null hoặc rỗng.");
            }
            Document doc;
            try {
                DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
                dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
                dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
                dbf.setXIncludeAware(false);
                dbf.setExpandEntityReferences(false);
                doc = dbf.newDocumentBuilder().parse(new InputSource(new StringReader(pomXml)));
            } catch (Exception cause) {
                throw new IllegalArgumentException("POM XML không hợp lệ hoặc chứa DOCTYPE không an toàn.", cause);
            }

            Element project = doc.getDocumentElement();
            if (project == null || !"project".equals(project.getNodeName())) {
                throw new IllegalArgumentException("Thẻ gốc phải là <project>.");
            }

            List<AuditFinding> findings = new ArrayList<>();
            Element properties = firstChildElement(project, "properties");
            String release = childText(properties, "maven.compiler.release");
            String source = childText(properties, "maven.compiler.source");
            String target = childText(properties, "maven.compiler.target");
            if (release.isEmpty() && (source.isEmpty() || target.isEmpty())) {
                findings.add(new AuditFinding(Rule.MISSING_COMPILER_RELEASE, "project"));
            }

            Element dependencies = firstChildElement(project, "dependencies");
            if (dependencies != null) {
                NodeList children = dependencies.getChildNodes();
                for (int i = 0; i < children.getLength(); i++) {
                    Node node = children.item(i);
                    if (node.getNodeType() != Node.ELEMENT_NODE || !"dependency".equals(node.getNodeName())) {
                        continue;
                    }
                    Element dep = (Element) node;
                    String groupId = childText(dep, "groupId");
                    String artifactId = childText(dep, "artifactId");
                    String coords = (groupId.isEmpty() ? "?" : groupId) + ":" + (artifactId.isEmpty() ? "?" : artifactId);
                    String scope = childText(dep, "scope");
                    if ("system".equalsIgnoreCase(scope)) {
                        findings.add(new AuditFinding(Rule.SYSTEM_SCOPE, coords));
                    }
                    String version = childText(dep, "version");
                    if (!version.isEmpty()) {
                        String upper = version.toUpperCase();
                        if ("LATEST".equals(upper)
                                || "RELEASE".equals(upper)
                                || version.contains("[")
                                || version.contains("(")
                                || version.contains(",")) {
                            findings.add(new AuditFinding(Rule.UNPINNED_VERSION, coords));
                        } else if (upper.contains("-SNAPSHOT")) {
                            findings.add(new AuditFinding(Rule.SNAPSHOT_DEPENDENCY, coords));
                        }
                    }
                }
            }
            return List.copyOf(findings);
            // SOLUTION-END
        }

        private static Element firstChildElement(Element parent, String tagName) {
            if (parent == null) {
                return null;
            }
            NodeList children = parent.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                Node node = children.item(i);
                if (node.getNodeType() == Node.ELEMENT_NODE && tagName.equals(node.getNodeName())) {
                    return (Element) node;
                }
            }
            return null;
        }

        private static String childText(Element parent, String tagName) {
            Element child = firstChildElement(parent, tagName);
            return child == null ? "" : child.getTextContent().strip();
        }
    }

    /** Hàm hỗ trợ cho test Q3: kiểm tra tổng hợp cấu hình multi-module có pin version không. */
    static boolean isVersionInheritedFromManagement(boolean declaredInDependencyManagement, String childDependencyVersion) {
        // SOLUTION-BEGIN throw Q3
        return declaredInDependencyManagement && (childDependencyVersion == null || childDependencyVersion.isBlank());
        // SOLUTION-END
    }

    /** Hàm hỗ trợ cho test Q5: kiểm tra checklist điều kiện build lặp lại tối thiểu. */
    static boolean meetsReproducibleBuildBaseline(boolean usesMavenWrapper, boolean pinnedPluginsAndDeps, boolean fixedOutputTimestamp) {
        // SOLUTION-BEGIN throw Q5
        return usesMavenWrapper && pinnedPluginsAndDeps && fixedOutputTimestamp;
        // SOLUTION-END
    }
}

/* ANSWER Q1:
 * SOLUTION-BEGIN
 * Thứ tự pha chính trong Maven default lifecycle khi chạy mvn verify là:
 * validate -> compile -> test -> package -> verify.
 * Pha verify chạy các kiểm tra tích hợp/kiểm toán trên gói artifact sau khi package xong.
 * SOLUTION-END
 */

/* ANSWER Q2:
 * SOLUTION-BEGIN
 * Maven chọn 1.5.0 theo quy tắc "nearest definition wins" (đường dẫn ngắn nhất tính từ root POM).
 * shared-core:1.5.0 nằm ở độ sâu 1 (khai báo trực tiếp), ngắn hơn shared-core:2.0.0 ở độ sâu 2 qua lib-b.
 * SOLUTION-END
 */

/* ANSWER Q3:
 * SOLUTION-BEGIN
 * dependencyManagement chỉ khai báo phiên bản và scope chuẩn cho các module con kế thừa,
 * không tự động kéo thư viện vào classpath. dependencies mới là nơi thực sự thêm thư viện
 * vào module; module con có thể bỏ <version> để nhận đúng phiên bản đã khóa trong dependencyManagement.
 * SOLUTION-END
 */

/* ANSWER Q5:
 * SOLUTION-BEGIN
 * Nếu không dùng mvnw, máy mới có thể dùng phiên bản Maven khác nhau với plugin mặc định khác nhau.
 * Nếu không pin version dependency/plugin (hoặc dùng LATEST/RELEASE/SNAPSHOT), repository từ xa có thể
 * phân giải ra phiên bản mới hơn sau 6 tháng, thay đổi bytecode hoặc hành vi runtime dù cùng commit.
 * SOLUTION-END
 */

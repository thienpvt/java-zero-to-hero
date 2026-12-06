package phase03.d01_srp;

import java.util.Objects;

/**
 * SRP — Bài 1: Cohesion và Coupling
 *
 * Nguồn: 03-clean-code-design-patterns.md, mục 1 (Single Responsibility Principle), câu 1–4.
 * Cần làm trước: không.
 * Cách làm: đọc kỹ code mẫu trong file rồi làm lần lượt từng câu; chạy test trong
 * {@code Ex01_CohesionAndCouplingTest} bằng nút ▶ (Ctrl+Shift+F10).
 *
 * ─────────────────────────────────────────────────────────────────────
 * <p>
 * Q1 [DỰ ĐOÁN + TỰ TRẢ LỜI] SRP có nghĩa là "một class chỉ được có một method" không?
 *   Bắt đầu   : đọc class {@code Money} bên dưới — có 3 method ({@code add}, {@code subtract},
 *               {@code formatVnd}) cùng thao tác trên field {@code cents}.
 *               Điền hằng số {@code Q1_MONEY_REASONS_TO_CHANGE} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q01_moneyCohesion_prediction}.
 *   Hoàn thành khi: test q01 xanh + viết xong khối ANSWER Q1 giải thích vì sao đếm số method
 *               không đo được SRP.
 * <p>
 * Q2 [DỰ ĐOÁN + TỰ TRẢ LỜI] "One reason to change" nên hiểu thế nào?
 *   Bắt đầu   : đọc class {@code CoupledOrderHelper} bên dưới — chỉ có 2 method nhưng trộn
 *               chính sách giảm giá VIP, định dạng header SMTP, và câu SQL bảng {@code orders}.
 *               Điền hằng số {@code Q2_COUPLED_HELPER_REASON_COUNT} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q02_coupledHelperReasons_prediction}.
 *   Hoàn thành khi: test q02 xanh + viết xong khối ANSWER Q2 gắn "reason to change" với actor
 *               hoặc nguồn yêu cầu thay đổi.
 * <p>
 * Q3 [DỰ ĐOÁN + CODE] Class quá lớn thường thể hiện dấu hiệu gì?
 *   Bắt đầu   : đọc class {@code BloatedReportService} bên dưới (4 nhóm field rời rạc không giao
 *               nhau). Điền {@code Q3_DISJOINT_RESPONSIBILITY_GROUPS} (thay {@code null}), rồi cài
 *               {@code extractCohesiveAuditLine(String orderId, String auditPrefix)} để tách riêng
 *               một trách nhiệm định dạng dòng audit.
 *   Code      : {@code extractCohesiveAuditLine} kiểm tra {@code orderId} và {@code auditPrefix}
 *               không null/rỗng (ném {@code IllegalArgumentException}), trả về
 *               {@code auditPrefix + ":" + orderId}.
 *   Kiểm chứng: chạy {@code q03_bloatedSignal_prediction} và {@code q03_extractCohesiveAuditLine}.
 *   Hoàn thành khi: mọi test q03 xanh + viết xong khối ANSWER Q3 phân biệt triệu chứng (nhiều dòng)
 *               với nguyên nhân gốc (low cohesion).
 * <p>
 * Q4 [DỰ ĐOÁN + TỰ TRẢ LỜI] Tách class quá nhỏ có thể gây vấn đề gì?
 *   Bắt đầu   : đọc {@code FragmentedDiscountFlow} bên dưới — 3 class siêu nhỏ chia sẻ
 *               {@code SharedAmountBox} có thể biến đổi trạng thái tại chỗ. Tính xem khi gọi
 *               {@code previewThenApplyReusingSharedBox(10_000)} (giảm 1_000 rồi cộng 10%, sau đó
 *               lại tái dùng chính {@code SharedAmountBox} đó thêm một lượt nữa), kết quả cuối là
 *               bao nhiêu. Điền {@code Q4_REUSED_SHARED_BOX_FINAL_CENTS} (thay {@code null}).
 *   Kiểm chứng: chạy {@code q04_fragmentedSharedState_prediction}.
 *   Hoàn thành khi: test q04 xanh + viết xong khối ANSWER Q4 nêu chi phí điều hướng và coupling
 *               ngầm qua shared state khi tách quá vụn.
 */
public class Ex01_CohesionAndCoupling {

    /**
     * Value object gắn kết cao (high cohesion): 3 method đều xoay quanh một biểu diễn tiền VND.
     */
    public static final class Money {

        private final long cents;

        public Money(long cents) {
            this.cents = cents;
        }

        public long cents() {
            return cents;
        }

        public Money add(Money other) {
            Objects.requireNonNull(other, "other");
            return new Money(Math.addExact(cents, other.cents));
        }

        public Money subtract(Money other) {
            Objects.requireNonNull(other, "other");
            return new Money(Math.subtractExact(cents, other.cents));
        }

        public String formatVnd() {
            return cents + " VND";
        }
    }

    /**
     * Ví dụ xấu (ít method nhưng low cohesion): chỉ có 2 method nhưng gộp 3 nguồn thay đổi:
     * (1) chính sách giảm giá VIP, (2) định dạng header email SMTP, (3) cấu trúc bảng SQL orders.
     */
    static final class CoupledOrderHelper {

        String applyVipAndBuildSmtpHeader(String customerEmail, long subtotalCents, boolean vip) {
            long finalCents = vip ? subtotalCents * 90 / 100 : subtotalCents;
            return "To: " + customerEmail + "\r\nX-Amount-Cents: " + finalCents;
        }

        String buildInsertSql(String orderId, long finalCents) {
            return "INSERT INTO orders(id, total_cents) VALUES ('" + orderId + "', " + finalCents + ")";
        }
    }

    /**
     * Ví dụ class phình to với 4 nhóm field hoàn toàn tách rời (thuế, SMTP, audit, DB):
     * mỗi method chỉ đụng một nhóm field riêng — dấu hiệu điển hình của low cohesion.
     */
    static final class BloatedReportService {

        private final int taxPercent = 10;
        private final String smtpFrom = "noreply@shop.local";
        private final String auditPrefix = "AUDIT";
        private final String dbTable = "order_reports";

        long calculateTax(long netCents) {
            return netCents * taxPercent / 100;
        }

        String buildEmailSubject(String orderId) {
            return "[" + smtpFrom + "] Order " + orderId;
        }

        String buildAuditLine(String orderId) {
            return auditPrefix + ":" + orderId;
        }

        String buildSelectSql(String orderId) {
            return "SELECT * FROM " + dbTable + " WHERE id = '" + orderId + "'";
        }
    }

    /** Hộp trạng thái dùng chung bị nhiều mảnh class nhỏ sửa tại chỗ. */
    static final class SharedAmountBox {
        long cents;

        SharedAmountBox(long cents) {
            this.cents = cents;
        }
    }

    static final class FixedCouponStep {
        void apply(SharedAmountBox box) {
            box.cents -= 1_000;
        }
    }

    static final class TenPercentFeeStep {
        void apply(SharedAmountBox box) {
            box.cents = box.cents * 110 / 100;
        }
    }

    /**
     * Luồng tách quá vụn: chia một phép tính đơn giản thành 3 class nhưng lại dùng chung
     * {@code SharedAmountBox} mutable; tái dùng cùng {@code box} ở bước preview và apply làm tiền bị
     * biến đổi hai lần liên tiếp.
     */
    static final class FragmentedDiscountFlow {

        private final FixedCouponStep couponStep = new FixedCouponStep();
        private final TenPercentFeeStep feeStep = new TenPercentFeeStep();

        long previewThenApplyReusingSharedBox(long initialCents) {
            SharedAmountBox sharedBox = new SharedAmountBox(initialCents);
            // Lượt 1 (preview): (10_000 - 1_000) * 110 / 100 = 9_900
            couponStep.apply(sharedBox);
            feeStep.apply(sharedBox);
            // Lượt 2 (apply lại dùng nhầm đúng sharedBox đang giữ 9_900): (9_900 - 1_000) * 110 / 100
            couponStep.apply(sharedBox);
            feeStep.apply(sharedBox);
            return sharedBox.cents;
        }
    }

    // Q1 — Money có 3 method (add, subtract, formatVnd), vậy có bao nhiêu lý do chính để thay đổi?
    static final Integer Q1_MONEY_REASONS_TO_CHANGE = null;

    // Q2 — CoupledOrderHelper chỉ có 2 method nhưng trộn bao nhiêu actor/nguồn thay đổi độc lập?
    static final Integer Q2_COUPLED_HELPER_REASON_COUNT = null;

    // Q3 — BloatedReportService có bao nhiêu nhóm trách nhiệm dùng field không giao nhau?
    static final Integer Q3_DISJOINT_RESPONSIBILITY_GROUPS = null;

    // Q4 — Giá trị cuối của previewThenApplyReusingSharedBox(10_000).
    static final Long Q4_REUSED_SHARED_BOX_FINAL_CENTS = null;

    /**
     * Tách riêng trách nhiệm định dạng dòng audit ra khỏi {@code BloatedReportService}.
     *
     * @param orderId mã đơn hàng, không được null hoặc rỗng/khoảng trắng
     * @param auditPrefix tiền tố audit, không được null hoặc rỗng/khoảng trắng
     * @return chuỗi đúng định dạng {@code <auditPrefix>:<orderId>}
     * @throws IllegalArgumentException nếu {@code orderId} hoặc {@code auditPrefix} null hoặc rỗng
     */
    static String extractCohesiveAuditLine(String orderId, String auditPrefix) {
        throw new UnsupportedOperationException("TODO Q3");
    }
}

/* ANSWER Q1:
 *
 */

/* ANSWER Q2:
 *
 */

/* ANSWER Q3:
 *
 */

/* ANSWER Q4:
 *
 */

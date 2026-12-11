package ledger.ui;

import ledger.exception.InvalidInputException;
import ledger.exception.LedgerException;
import ledger.exception.StorageException;
import ledger.model.Expense;
import ledger.model.MonthlySummary;
import ledger.model.PaymentMethod;
import ledger.model.Transaction;
import ledger.model.TransactionType;
import ledger.service.LedgerService;

import java.io.PrintStream;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static ledger.ui.TextFormat.bar;
import static ledger.ui.TextFormat.line;
import static ledger.ui.TextFormat.padLeft;
import static ledger.ui.TextFormat.padRight;
import static ledger.ui.TextFormat.won;

/**
 * 콘솔 메뉴 화면. 사용자 입력을 받아 {@link LedgerService}를 호출하고 결과를 출력한다.
 * 화면 처리만 담당하고 계산·저장은 서비스에 맡긴다.
 */
public class ConsoleUI {
    private static final int TABLE_WIDTH = 86;

    private final LedgerService service;
    private final InputReader input;
    private final PrintStream out;

    public ConsoleUI(LedgerService service, InputReader input, PrintStream out) {
        this.service = service;
        this.input = input;
        this.out = out;
    }

    public void run() {
        printBanner();
        try {
            while (true) {
                printMenu();
                int choice = input.readInt("메뉴 선택 > ", 0, 11);
                out.println();
                if (choice == 0) {
                    break;
                }
                try {
                    handle(choice);
                } catch (StorageException e) {
                    out.println("[저장 오류] " + e.getMessage());
                    out.println("           변경 내용은 취소되었습니다. 파일 권한이나 디스크 공간을 확인하세요.");
                } catch (LedgerException e) {
                    out.println("[오류] " + e.getMessage());
                }
                out.println();
            }
        } catch (InputClosedException e) {
            out.println();
        }
        out.println("가계부를 종료합니다. 모든 내용은 이미 파일에 저장되어 있습니다.");
    }

    private void printBanner() {
        out.println("==============================================");
        out.println("            나의 가계부 (Household Ledger)");
        out.println("==============================================");
        out.printf("저장된 내역 %d건 | 현재 잔액 %s%n%n", service.size(), won(service.getTotalBalance()));
    }

    private void printMenu() {
        out.println("------------------- 메뉴 --------------------");
        out.println(" 1. 수입 등록          2. 지출 등록");
        out.println(" 3. 전체 내역 조회     4. 내역 수정");
        out.println(" 5. 내역 삭제          6. 카테고리별 검색");
        out.println(" 7. 기간별 검색        8. 키워드(메모) 검색");
        out.println(" 9. 월별 합계         10. 월별 추이");
        out.println("11. 카테고리별 통계    0. 종료");
        out.println("---------------------------------------------");
    }

    private void handle(int choice) throws LedgerException {
        switch (choice) {
            case 1: addTransaction(TransactionType.INCOME); break;
            case 2: addTransaction(TransactionType.EXPENSE); break;
            case 3: showAll(); break;
            case 4: updateTransaction(); break;
            case 5: deleteTransaction(); break;
            case 6: searchByCategory(); break;
            case 7: searchByPeriod(); break;
            case 8: searchByKeyword(); break;
            case 9: showMonthlySummary(); break;
            case 10: showMonthlyTrend(); break;
            case 11: showCategoryStats(); break;
            default: out.println("잘못된 메뉴입니다.");
        }
    }

    // ===================== 1, 2. 등록 =====================

    private void addTransaction(TransactionType type) throws LedgerException {
        out.println("[" + type.getLabel() + " 등록]");
        showCategoryHint(type);
        LocalDate today = LocalDate.now();
        LocalDate date = input.readDate("날짜 (yyyy-MM-dd, 엔터=오늘 " + today + "): ", today);
        String category = input.readNonEmpty("카테고리: ");
        long amount = input.readAmount("금액(원): ", false);
        PaymentMethod payment = null;
        if (type == TransactionType.EXPENSE) {
            payment = input.readPaymentMethod("결제 수단 번호: ", false);
        }
        String memo = input.readLine("메모 (선택): ");

        Transaction t = type == TransactionType.INCOME
                ? service.addIncome(date, category, amount, memo)
                : service.addExpense(date, category, amount, memo, payment);
        out.println("=> " + t.getId() + "번 " + type.getLabel() + " 내역이 저장되었습니다.");
    }

    private void showCategoryHint(TransactionType type) {
        Set<String> used = service.getCategories(type);
        String examples = type == TransactionType.INCOME
                ? "월급, 용돈, 아르바이트, 이자"
                : "식비, 교통, 주거, 통신, 쇼핑, 문화, 의료";
        out.println("   예시: " + examples);
        if (!used.isEmpty()) {
            out.println("   사용 중: " + String.join(", ", used));
        }
    }

    // ===================== 3. 전체 조회 =====================

    private void showAll() {
        List<Transaction> all = service.getAll();
        out.println("[전체 내역]");
        printTable(all);
        if (!all.isEmpty()) {
            out.println("전체 잔액: " + won(service.getTotalBalance()));
        }
    }

    // ===================== 4. 수정 =====================

    private void updateTransaction() throws LedgerException {
        out.println("[내역 수정]");
        int id = input.readId("수정할 번호: ");
        Transaction t = service.findById(id); // 없으면 TransactionNotFoundException
        printTable(List.of(t));
        out.println("변경할 항목만 입력하세요. (엔터 = 그대로 유지)");

        LocalDate date = input.readDate("날짜 [" + t.getDate() + "]: ", null);
        String category = emptyToNull(input.readLine("카테고리 [" + t.getCategory() + "]: "));
        Long amount = input.readAmount("금액 [" + t.getAmount() + "]: ", true);
        PaymentMethod payment = null;
        if (t instanceof Expense) {
            payment = input.readPaymentMethod(
                    "결제 수단 [" + ((Expense) t).getPaymentMethod().getLabel() + "]: ", true);
        }
        String memoInput = input.readLine("메모 [" + t.getMemo() + "] (지우려면 -): ");
        String memo = memoInput.equals("-") ? "" : emptyToNull(memoInput);

        Transaction updated = service.update(id, date, category, amount, memo, payment);
        out.println("=> 수정되었습니다.");
        printTable(List.of(updated));
    }

    private static String emptyToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    // ===================== 5. 삭제 =====================

    private void deleteTransaction() throws LedgerException {
        out.println("[내역 삭제]");
        int id = input.readId("삭제할 번호: ");
        Transaction t = service.findById(id);
        printTable(List.of(t));
        if (input.confirm("정말 삭제할까요?")) {
            service.delete(id);
            out.println("=> " + id + "번 내역이 삭제되었습니다.");
        } else {
            out.println("=> 삭제를 취소했습니다.");
        }
    }

    // ===================== 6~8. 검색 =====================

    private void searchByCategory() {
        out.println("[카테고리별 검색]");
        Set<String> categories = service.getCategories(null);
        if (!categories.isEmpty()) {
            out.println("   사용 중: " + String.join(", ", categories));
        }
        String keyword = input.readNonEmpty("카테고리 (일부만 입력해도 됨): ");
        out.println("   0) 전체  1) 수입만  2) 지출만");
        int t = input.readInt("구분: ", 0, 2);
        TransactionType type = t == 1 ? TransactionType.INCOME : t == 2 ? TransactionType.EXPENSE : null;
        out.println();
        printResultWithTotal(service.searchByCategory(keyword, type));
    }

    private void searchByPeriod() throws InvalidInputException {
        out.println("[기간별 검색]");
        LocalDate today = LocalDate.now();
        LocalDate firstDay = today.withDayOfMonth(1);
        LocalDate from = input.readDate("시작일 (엔터=" + firstDay + "): ", firstDay);
        LocalDate to = input.readDate("종료일 (엔터=" + today + "): ", today);
        out.println();
        printResultWithTotal(service.searchByPeriod(from, to));
    }

    private void searchByKeyword() throws InvalidInputException {
        out.println("[키워드 검색] 메모와 카테고리에서 찾습니다.");
        String keyword = input.readNonEmpty("검색어: ");
        out.println();
        printResultWithTotal(service.searchByKeyword(keyword));
    }

    private void printResultWithTotal(List<Transaction> result) {
        printTable(result);
        if (result.isEmpty()) {
            return;
        }
        long income = 0;
        long expense = 0;
        for (Transaction t : result) {
            if (t.getType() == TransactionType.INCOME) {
                income += t.getAmount();
            } else {
                expense += t.getAmount();
            }
        }
        out.printf("검색 결과 %d건 | 수입 %s | 지출 %s%n", result.size(), won(income), won(expense));
    }

    // ===================== 9. 월별 합계 =====================

    private void showMonthlySummary() {
        YearMonth now = YearMonth.now();
        YearMonth month = input.readYearMonth("조회할 연월 (yyyy-MM, 엔터=" + now + "): ", now);
        MonthlySummary s = service.getMonthlySummary(month);
        out.println();
        out.println("[" + month.getYear() + "년 " + month.getMonthValue() + "월 합계]");
        if (s.getTotalCount() == 0) {
            out.println("해당 월의 내역이 없습니다.");
            return;
        }
        out.println(line(40));
        out.println(padRight("총 수입", 12) + padLeft(won(s.getTotalIncome()), 18) + "  (" + s.getIncomeCount() + "건)");
        out.println(padRight("총 지출", 12) + padLeft(won(s.getTotalExpense()), 18) + "  (" + s.getExpenseCount() + "건)");
        out.println(line(40));
        String label = s.getBalance() >= 0 ? "잔액(흑자)" : "잔액(적자)";
        out.println(padRight(label, 12) + padLeft(won(s.getBalance()), 18));
        if (s.getSpendingRate() >= 0) {
            out.printf("수입 대비 지출: %.1f%%%n", s.getSpendingRate());
        }
        int days = month.equals(YearMonth.now()) ? LocalDate.now().getDayOfMonth() : month.lengthOfMonth();
        out.println("하루 평균 지출: " + won(s.getTotalExpense() / days));

        Map<String, Long> top = service.getCategoryTotals(month, TransactionType.EXPENSE);
        if (!top.isEmpty()) {
            Map.Entry<String, Long> first = top.entrySet().iterator().next();
            out.println("가장 많이 쓴 곳: " + first.getKey() + " (" + won(first.getValue()) + ")");
        }
        out.println();
        out.println("- " + month + " 상세 내역 -");
        printTable(service.getByMonth(month));
    }

    // ===================== 10. 월별 추이 =====================

    private void showMonthlyTrend() {
        Map<YearMonth, MonthlySummary> trend = service.getMonthlyTrend();
        out.println("[월별 추이]");
        if (trend.isEmpty()) {
            out.println("등록된 내역이 없습니다.");
            return;
        }
        long maxExpense = 1;
        for (MonthlySummary s : trend.values()) {
            maxExpense = Math.max(maxExpense, s.getTotalExpense());
        }
        out.println(padRight("연월", 9) + padLeft("수입", 15) + padLeft("지출", 15) + padLeft("잔액", 15)
                + "  지출 그래프");
        out.println(line(TABLE_WIDTH));
        long totalIn = 0;
        long totalOut = 0;
        for (MonthlySummary s : trend.values()) {
            out.println(padRight(s.getMonth().toString(), 9)
                    + padLeft(won(s.getTotalIncome()), 15)
                    + padLeft(won(s.getTotalExpense()), 15)
                    + padLeft(won(s.getBalance()), 15)
                    + "  " + bar((double) s.getTotalExpense() / maxExpense, 20));
            totalIn += s.getTotalIncome();
            totalOut += s.getTotalExpense();
        }
        out.println(line(TABLE_WIDTH));
        out.println(padRight("합계", 9) + padLeft(won(totalIn), 15) + padLeft(won(totalOut), 15)
                + padLeft(won(totalIn - totalOut), 15));
        out.println("월 평균 지출: " + won(totalOut / trend.size()));
    }

    // ===================== 11. 카테고리별 통계 =====================

    private void showCategoryStats() {
        out.println("[카테고리별 통계]");
        YearMonth month = input.readYearMonth("연월 (yyyy-MM, 엔터=전체 기간): ", null);
        out.println("   1) 지출  2) 수입");
        TransactionType type = input.readInt("구분: ", 1, 2) == 1 ? TransactionType.EXPENSE : TransactionType.INCOME;

        Map<String, Long> totals = service.getCategoryTotals(month, type);
        String period = month == null ? "전체 기간" : month.toString();
        out.println();
        out.println("- " + period + " " + type.getLabel() + " 카테고리 순위 -");
        if (totals.isEmpty()) {
            out.println("해당 조건의 내역이 없습니다.");
            return;
        }
        long sum = 0;
        for (long v : totals.values()) {
            sum += v;
        }
        int rank = 1;
        for (Map.Entry<String, Long> e : totals.entrySet()) {
            double ratio = (double) e.getValue() / sum;
            out.println(padLeft(rank++ + ".", 3) + " " + padRight(e.getKey(), 12)
                    + padLeft(won(e.getValue()), 15)
                    + padLeft(String.format("%.1f%%", ratio * 100), 7) + "  " + bar(ratio, 25));
        }
        out.println(line(70));
        out.println("    " + padRight("합계", 12) + padLeft(won(sum), 15));

        if (type == TransactionType.EXPENSE) {
            out.println();
            out.println("- 결제 수단별 지출 -");
            for (Map.Entry<PaymentMethod, Long> e : service.getPaymentTotals(month).entrySet()) {
                double ratio = (double) e.getValue() / sum;
                out.println("    " + padRight(e.getKey().getLabel(), 12) + padLeft(won(e.getValue()), 15)
                        + padLeft(String.format("%.1f%%", ratio * 100), 7));
            }
        }
    }

    // ===================== 공통: 표 출력 =====================

    private void printTable(List<Transaction> list) {
        if (list.isEmpty()) {
            out.println("(내역이 없습니다)");
            return;
        }
        out.println(padLeft("번호", 4) + "  " + padRight("날짜", 10) + "  " + padRight("구분", 4) + "  "
                + padRight("카테고리", 12) + padLeft("금액", 15) + "  " + padRight("결제", 8) + "  메모");
        out.println(line(TABLE_WIDTH));
        for (Transaction t : list) {
            String amount = t.getType().getSymbol() + won(t.getAmount());
            out.println(padLeft(String.valueOf(t.getId()), 4) + "  "
                    + padRight(t.getDate().toString(), 10) + "  "
                    + padRight(t.getType().getLabel(), 4) + "  "
                    + padRight(t.getCategory(), 12)
                    + padLeft(amount, 15) + "  "
                    + padRight(t.getDetail(), 8) + "  "
                    + TextFormat.truncate(t.getMemo(), 26));
        }
        out.println(line(TABLE_WIDTH));
    }
}

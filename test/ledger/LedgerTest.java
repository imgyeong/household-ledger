package ledger;

import ledger.exception.InvalidInputException;
import ledger.exception.LedgerException;
import ledger.exception.StorageException;
import ledger.exception.TransactionNotFoundException;
import ledger.model.Expense;
import ledger.model.MonthlySummary;
import ledger.model.PaymentMethod;
import ledger.model.Transaction;
import ledger.model.TransactionType;
import ledger.repository.CsvTransactionRepository;
import ledger.repository.InMemoryTransactionRepository;
import ledger.repository.TransactionRepository;
import ledger.service.LedgerService;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * 외부 라이브러리(JUnit) 없이 실행할 수 있는 간단한 테스트 모음.
 * 실행: java -cp out ledger.LedgerTest
 */
public class LedgerTest {
    private static int passed = 0;
    private static final List<String> failures = new ArrayList<>();

    interface TestCase {
        void run() throws Exception;
    }

    public static void main(String[] args) {
        test("수입/지출 등록 후 번호가 1부터 자동 증가", LedgerTest::addAssignsIds);
        test("금액 0 이하 등록 시 InvalidInputException", LedgerTest::rejectsNonPositiveAmount);
        test("빈 카테고리 등록 시 InvalidInputException", LedgerTest::rejectsEmptyCategory);
        test("너무 큰 금액(1조 초과) 거부", LedgerTest::rejectsTooLargeAmount);
        test("수정: 입력한 항목만 바뀌고 나머지는 유지", LedgerTest::updateChangesOnlyGivenFields);
        test("수정 값이 잘못되면 기존 내역이 그대로 유지", LedgerTest::invalidUpdateKeepsOriginal);
        test("삭제 후 조회 시 TransactionNotFoundException", LedgerTest::deleteRemoves);
        test("없는 번호 수정/삭제 시 TransactionNotFoundException", LedgerTest::notFound);
        test("카테고리 부분 검색 + 수입/지출 필터", LedgerTest::searchByCategory);
        test("기간 검색 (양 끝 포함), 시작일>종료일 거부", LedgerTest::searchByPeriod);
        test("키워드 검색 (메모/카테고리, 대소문자 무시)", LedgerTest::searchByKeyword);
        test("월별 합계: 수입·지출·잔액·건수", LedgerTest::monthlySummary);
        test("월별 추이는 월 오름차순", LedgerTest::monthlyTrendSorted);
        test("카테고리 통계는 금액 큰 순", LedgerTest::categoryTotalsSorted);
        test("CSV 저장 → 다시 불러오기 (쉼표·따옴표 메모 포함)", LedgerTest::csvRoundTrip);
        test("다시 불러온 뒤 새 번호는 최대 번호+1", LedgerTest::nextIdAfterReload);
        test("손상된 CSV 줄은 건너뛰고 경고", LedgerTest::corruptedLinesSkipped);
        test("파일이 없으면 빈 가계부로 시작", LedgerTest::missingFileStartsEmpty);
        test("저장 실패 시 메모리 변경도 취소(롤백)", LedgerTest::rollbackOnSaveFailure);
        test("모든 변경은 자동 저장된다", LedgerTest::autoSave);

        System.out.println();
        System.out.printf("결과: 총 %d개 중 %d개 통과, %d개 실패%n",
                passed + failures.size(), passed, failures.size());
        if (!failures.isEmpty()) {
            failures.forEach(f -> System.out.println("  실패: " + f));
            System.exit(1);
        }
    }

    // ===================== 테스트 =====================

    static void addAssignsIds() throws Exception {
        LedgerService s = newService();
        Transaction a = s.addIncome(d("2026-12-01"), "월급", 3_000_000, "급여");
        Transaction b = s.addExpense(d("2026-12-02"), "식비", 12_000, "점심", PaymentMethod.CARD);
        check(a.getId() == 1 && b.getId() == 2, "번호 1, 2");
        check(a.getType() == TransactionType.INCOME, "수입 종류");
        check(b instanceof Expense && ((Expense) b).getPaymentMethod() == PaymentMethod.CARD, "지출+카드");
        check(s.getTotalBalance() == 2_988_000, "잔액 계산");
    }

    static void rejectsNonPositiveAmount() throws Exception {
        LedgerService s = newService();
        expect(InvalidInputException.class, () -> s.addExpense(d("2026-12-01"), "식비", 0, "", PaymentMethod.CASH));
        expect(InvalidInputException.class, () -> s.addIncome(d("2026-12-01"), "용돈", -500, ""));
        check(s.size() == 0, "잘못된 데이터는 추가되지 않음");
    }

    static void rejectsEmptyCategory() throws Exception {
        LedgerService s = newService();
        expect(InvalidInputException.class, () -> s.addIncome(d("2026-12-01"), "   ", 1000, ""));
    }

    static void rejectsTooLargeAmount() throws Exception {
        LedgerService s = newService();
        expect(InvalidInputException.class,
                () -> s.addIncome(d("2026-12-01"), "로또", Transaction.MAX_AMOUNT + 1, ""));
    }

    static void updateChangesOnlyGivenFields() throws Exception {
        LedgerService s = newService();
        s.addExpense(d("2026-12-01"), "식비", 10_000, "점심", PaymentMethod.CARD);
        Transaction u = s.update(1, null, "외식", 15_000L, null, PaymentMethod.CASH);
        check(u.getCategory().equals("외식") && u.getAmount() == 15_000, "변경된 값");
        check(u.getDate().equals(d("2026-12-01")) && u.getMemo().equals("점심"), "유지된 값");
        check(((Expense) s.findById(1)).getPaymentMethod() == PaymentMethod.CASH, "결제수단 변경");
    }

    static void invalidUpdateKeepsOriginal() throws Exception {
        LedgerService s = newService();
        s.addExpense(d("2026-12-01"), "식비", 10_000, "점심", PaymentMethod.CARD);
        expect(InvalidInputException.class, () -> s.update(1, d("2026-12-05"), "", -1L, null, null));
        Transaction t = s.findById(1);
        check(t.getDate().equals(d("2026-12-01")) && t.getAmount() == 10_000 && t.getCategory().equals("식비"),
                "원래 값 유지");
    }

    static void deleteRemoves() throws Exception {
        LedgerService s = newService();
        s.addIncome(d("2026-12-01"), "용돈", 100_000, "");
        s.addIncome(d("2026-12-02"), "용돈", 200_000, "");
        s.delete(1);
        check(s.size() == 1, "1건 남음");
        expect(TransactionNotFoundException.class, () -> s.findById(1));
    }

    static void notFound() throws Exception {
        LedgerService s = newService();
        expect(TransactionNotFoundException.class, () -> s.delete(99));
        expect(TransactionNotFoundException.class, () -> s.update(99, null, "x", null, null, null));
    }

    static void searchByCategory() throws Exception {
        LedgerService s = sampleService();
        check(s.searchByCategory("식", null).size() == 3, "'식' 포함 3건(식비 2 + 외식 1)");
        check(s.searchByCategory("식비", TransactionType.EXPENSE).size() == 2, "식비 지출 2건");
        check(s.searchByCategory("식비", TransactionType.INCOME).isEmpty(), "식비 수입 0건");
        check(s.searchByCategory("없는카테고리", null).isEmpty(), "결과 없음");
    }

    static void searchByPeriod() throws Exception {
        LedgerService s = sampleService();
        check(s.searchByPeriod(d("2026-11-30"), d("2026-12-01")).size() == 3, "11/30~12/1 3건");
        expect(InvalidInputException.class, () -> s.searchByPeriod(d("2026-12-31"), d("2026-12-01")));
    }

    static void searchByKeyword() throws Exception {
        LedgerService s = sampleService();
        check(s.searchByKeyword("점심").size() == 1, "메모 검색");
        check(s.searchByKeyword("NETFLIX").size() == 1, "대소문자 무시");
        expect(InvalidInputException.class, () -> s.searchByKeyword("  "));
    }

    static void monthlySummary() throws Exception {
        LedgerService s = sampleService();
        MonthlySummary dec = s.getMonthlySummary(YearMonth.of(2026, 12));
        check(dec.getTotalIncome() == 3_000_000, "12월 수입");
        check(dec.getTotalExpense() == 12_000 + 30_000 + 13_500, "12월 지출");
        check(dec.getBalance() == 3_000_000 - 55_500, "12월 잔액");
        check(dec.getIncomeCount() == 1 && dec.getExpenseCount() == 3, "건수");
        check(s.getMonthlySummary(YearMonth.of(2025, 1)).getTotalCount() == 0, "빈 달");
    }

    static void monthlyTrendSorted() throws Exception {
        LedgerService s = sampleService();
        Iterator<YearMonth> it = s.getMonthlyTrend().keySet().iterator();
        check(it.next().equals(YearMonth.of(2026, 11)) && it.next().equals(YearMonth.of(2026, 12)), "11월→12월");
    }

    static void categoryTotalsSorted() throws Exception {
        LedgerService s = sampleService();
        Map<String, Long> totals = s.getCategoryTotals(null, TransactionType.EXPENSE);
        Iterator<Map.Entry<String, Long>> it = totals.entrySet().iterator();
        Map.Entry<String, Long> first = it.next();
        check(first.getKey().equals("외식") && first.getValue() == 30_000, "1위 외식 30,000");
        long prev = first.getValue();
        while (it.hasNext()) {
            long v = it.next().getValue();
            check(v <= prev, "내림차순");
            prev = v;
        }
    }

    static void csvRoundTrip() throws Exception {
        Path file = tempFile();
        LedgerService s = new LedgerService(new CsvTransactionRepository(file));
        s.addIncome(d("2026-12-01"), "월급", 3_000_000, "12월, \"보너스\" 포함");
        s.addExpense(d("2026-12-02"), "식비", 12_000, "점심", PaymentMethod.TRANSFER);

        LedgerService reloaded = new LedgerService(new CsvTransactionRepository(file));
        List<String> warnings = reloaded.load();
        check(warnings.isEmpty(), "경고 없음");
        check(reloaded.size() == 2, "2건 복원");
        check(reloaded.findById(1).getMemo().equals("12월, \"보너스\" 포함"), "특수문자 메모 복원");
        check(((Expense) reloaded.findById(2)).getPaymentMethod() == PaymentMethod.TRANSFER, "결제수단 복원");
    }

    static void nextIdAfterReload() throws Exception {
        Path file = tempFile();
        LedgerService s = new LedgerService(new CsvTransactionRepository(file));
        s.addIncome(d("2026-12-01"), "a", 1, "");
        s.addIncome(d("2026-12-01"), "b", 1, "");
        s.addIncome(d("2026-12-01"), "c", 1, "");
        s.delete(2);
        LedgerService reloaded = new LedgerService(new CsvTransactionRepository(file));
        reloaded.load();
        check(reloaded.addIncome(d("2026-12-02"), "d", 1, "").getId() == 4, "새 번호 4");
    }

    static void corruptedLinesSkipped() throws Exception {
        Path file = tempFile();
        Files.writeString(file, String.join("\n",
                CsvTransactionRepository.HEADER,
                "1,2026-12-01,INCOME,용돈,50000,,정상",
                "2,2026-13-45,EXPENSE,식비,1000,CARD,잘못된 날짜",
                "3,2026-12-02,EXPENSE,식비,abc,CARD,잘못된 금액",
                "4,2026-12-02,UNKNOWN,식비,1000,CARD,잘못된 종류",
                "5,2026-12-02,EXPENSE,식비",
                "1,2026-12-03,INCOME,중복,100,,중복 번호",
                "6,2026-12-03,EXPENSE,교통,1250,CASH,정상"), StandardCharsets.UTF_8);
        LedgerService s = new LedgerService(new CsvTransactionRepository(file));
        List<String> warnings = s.load();
        check(s.size() == 2, "정상 2건만 로드 (실제 " + s.size() + ")");
        check(warnings.size() == 5, "경고 5건 (실제 " + warnings.size() + ")");
    }

    static void missingFileStartsEmpty() throws Exception {
        Path file = tempFile();
        Files.delete(file);
        LedgerService s = new LedgerService(new CsvTransactionRepository(file));
        check(s.load().isEmpty() && s.size() == 0, "빈 상태");
    }

    static void rollbackOnSaveFailure() throws Exception {
        FailingRepository repo = new FailingRepository();
        LedgerService s = new LedgerService(repo);
        s.addIncome(d("2026-12-01"), "용돈", 1000, "");
        repo.fail = true;
        expect(StorageException.class, () -> s.addIncome(d("2026-12-02"), "용돈", 2000, ""));
        expect(StorageException.class, () -> s.delete(1));
        check(s.size() == 1 && s.findById(1).getAmount() == 1000, "원래 상태 유지");
        repo.fail = false;
        check(s.addIncome(d("2026-12-03"), "용돈", 3000, "").getId() == 2, "번호도 롤백되어 2");
    }

    static void autoSave() throws Exception {
        InMemoryTransactionRepository repo = new InMemoryTransactionRepository();
        LedgerService s = new LedgerService(repo);
        s.addIncome(d("2026-12-01"), "용돈", 1000, "");
        s.update(1, null, null, 2000L, null, null);
        s.delete(1);
        check(repo.getSaveCount() == 3, "등록·수정·삭제 각각 저장");
    }

    // ===================== 도우미 =====================

    /** fail=true 로 설정하면 저장할 때 StorageException을 던지는 저장소 (디스크 오류 흉내). */
    static class FailingRepository implements TransactionRepository {
        private final InMemoryTransactionRepository delegate = new InMemoryTransactionRepository();
        boolean fail;

        @Override
        public List<Transaction> loadAll() {
            return delegate.loadAll();
        }

        @Override
        public void saveAll(List<Transaction> transactions) throws StorageException {
            if (fail) {
                throw new StorageException("디스크 오류(테스트)", new java.io.IOException("disk full"));
            }
            delegate.saveAll(transactions);
        }

        @Override
        public List<String> getLoadWarnings() {
            return delegate.getLoadWarnings();
        }
    }

    private static LedgerService newService() {
        return new LedgerService(new InMemoryTransactionRepository());
    }

    private static LedgerService sampleService() throws LedgerException {
        LedgerService s = newService();
        s.addIncome(d("2026-11-25"), "용돈", 500_000, "11월 용돈");
        s.addExpense(d("2026-11-30"), "식비", 8_000, "학식", PaymentMethod.CARD);
        s.addIncome(d("2026-12-01"), "월급", 3_000_000, "12월 급여");
        s.addExpense(d("2026-12-01"), "식비", 12_000, "점심", PaymentMethod.CARD);
        s.addExpense(d("2026-12-05"), "외식", 30_000, "가족 저녁", PaymentMethod.CASH);
        s.addExpense(d("2026-12-10"), "구독", 13_500, "Netflix", PaymentMethod.CARD);
        return s;
    }

    private static Path tempFile() throws Exception {
        Path p = Files.createTempFile("ledger-test", ".csv");
        p.toFile().deleteOnExit();
        return p;
    }

    private static LocalDate d(String s) {
        return LocalDate.parse(s);
    }

    private static void test(String name, TestCase tc) {
        try {
            tc.run();
            passed++;
            System.out.println("[PASS] " + name);
        } catch (Throwable e) {
            failures.add(name + " → " + e.getMessage());
            System.out.println("[FAIL] " + name + " → " + e);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void expect(Class<? extends Exception> type, TestCase tc) {
        try {
            tc.run();
        } catch (Exception e) {
            if (type.isInstance(e)) {
                return;
            }
            throw new AssertionError(type.getSimpleName() + " 예상, 실제: " + e);
        }
        throw new AssertionError(type.getSimpleName() + " 예상, 예외 없음");
    }
}

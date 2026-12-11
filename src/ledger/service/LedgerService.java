package ledger.service;

import ledger.exception.InvalidInputException;
import ledger.exception.StorageException;
import ledger.exception.TransactionNotFoundException;
import ledger.model.Expense;
import ledger.model.MonthlySummary;
import ledger.model.PaymentMethod;
import ledger.model.Transaction;
import ledger.model.TransactionFactory;
import ledger.model.TransactionType;
import ledger.repository.TransactionRepository;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * 가계부의 핵심 기능(등록·조회·수정·삭제·검색·통계)을 담당한다.
 *
 * <ul>
 *   <li>{@code ArrayList} : 전체 거래 목록 보관 (순서 유지)</li>
 *   <li>{@code HashMap}   : 거래 번호 → 거래, 번호로 빠르게 찾기 위한 색인</li>
 *   <li>{@code TreeMap}/{@code TreeSet} : 월별 통계·카테고리 목록을 정렬된 상태로 제공</li>
 * </ul>
 * 데이터가 바뀔 때마다 저장소에 자동 저장하며, 저장에 실패하면 변경을 되돌린다.
 */
public class LedgerService {
    private final TransactionRepository repository;
    private final List<Transaction> transactions = new ArrayList<>();
    private final Map<Integer, Transaction> index = new HashMap<>();
    private int nextId = 1;

    public LedgerService(TransactionRepository repository) {
        this.repository = repository;
    }

    // ===================== 불러오기 / 저장 =====================

    /** 저장소에서 데이터를 불러온다. 반환값은 건너뛴 손상 데이터 경고 목록. */
    public List<String> load() throws StorageException {
        List<Transaction> loaded = repository.loadAll();
        transactions.clear();
        index.clear();
        nextId = 1;
        for (Transaction t : loaded) {
            transactions.add(t);
            index.put(t.getId(), t);
            nextId = Math.max(nextId, t.getId() + 1);
        }
        return repository.getLoadWarnings();
    }

    /** 현재 상태를 저장한다. 실패하면 backup 상태로 되돌리고 예외를 다시 던진다. */
    private void persistOrRollback(List<Transaction> backup, int backupNextId) throws StorageException {
        try {
            repository.saveAll(getAll());
        } catch (StorageException e) {
            transactions.clear();
            transactions.addAll(backup);
            index.clear();
            for (Transaction t : backup) {
                index.put(t.getId(), t);
            }
            nextId = backupNextId;
            throw e;
        }
    }

    // ===================== 등록 =====================

    public Transaction addIncome(LocalDate date, String category, long amount, String memo)
            throws InvalidInputException, StorageException {
        return add(TransactionType.INCOME, date, category, amount, memo, null);
    }

    public Transaction addExpense(LocalDate date, String category, long amount, String memo,
                                  PaymentMethod payment) throws InvalidInputException, StorageException {
        return add(TransactionType.EXPENSE, date, category, amount, memo, payment);
    }

    private Transaction add(TransactionType type, LocalDate date, String category, long amount,
                            String memo, PaymentMethod payment)
            throws InvalidInputException, StorageException {
        Transaction t = TransactionFactory.create(nextId, type, date, category, amount, memo, payment);
        List<Transaction> backup = new ArrayList<>(transactions);
        int backupNextId = nextId;
        transactions.add(t);
        index.put(t.getId(), t);
        nextId++;
        persistOrRollback(backup, backupNextId);
        return t;
    }

    // ===================== 조회 =====================

    public Transaction findById(int id) throws TransactionNotFoundException {
        Transaction t = index.get(id);
        if (t == null) {
            throw new TransactionNotFoundException(id);
        }
        return t;
    }

    /** 날짜순으로 정렬된 전체 목록(복사본). */
    public List<Transaction> getAll() {
        List<Transaction> copy = new ArrayList<>(transactions);
        Collections.sort(copy);
        return copy;
    }

    public int size() {
        return transactions.size();
    }

    // ===================== 수정 =====================

    /**
     * 거래를 수정한다. 인자가 null이면 기존 값을 유지한다.
     * 새 값 전체를 검증한 뒤 한 번에 교체하므로, 일부만 바뀌는 일이 없다.
     */
    public Transaction update(int id, LocalDate date, String category, Long amount, String memo,
                              PaymentMethod payment)
            throws TransactionNotFoundException, InvalidInputException, StorageException {
        Transaction old = findById(id);
        PaymentMethod oldPayment = old instanceof Expense ? ((Expense) old).getPaymentMethod() : null;
        Transaction updated = TransactionFactory.create(
                id,
                old.getType(),
                date != null ? date : old.getDate(),
                category != null ? category : old.getCategory(),
                amount != null ? amount : old.getAmount(),
                memo != null ? memo : old.getMemo(),
                payment != null ? payment : oldPayment);

        List<Transaction> backup = new ArrayList<>(transactions);
        transactions.set(transactions.indexOf(old), updated);
        index.put(id, updated);
        persistOrRollback(backup, nextId);
        return updated;
    }

    // ===================== 삭제 =====================

    public Transaction delete(int id) throws TransactionNotFoundException, StorageException {
        Transaction t = findById(id);
        List<Transaction> backup = new ArrayList<>(transactions);
        transactions.remove(t);
        index.remove(id);
        persistOrRollback(backup, nextId);
        return t;
    }

    // ===================== 검색 =====================

    /** 카테고리 이름에 키워드가 포함된 내역 (대소문자 무시). type이 null이면 수입·지출 모두. */
    public List<Transaction> searchByCategory(String keyword, TransactionType type) {
        String k = keyword == null ? "" : keyword.trim().toLowerCase();
        return filter(t -> t.getCategory().toLowerCase().contains(k)
                && (type == null || t.getType() == type));
    }

    /** 기간(시작일~종료일, 양 끝 포함) 검색. */
    public List<Transaction> searchByPeriod(LocalDate from, LocalDate to) throws InvalidInputException {
        if (from == null || to == null) {
            throw new InvalidInputException("시작일과 종료일을 모두 입력해야 합니다.");
        }
        if (from.isAfter(to)) {
            throw new InvalidInputException("시작일이 종료일보다 늦습니다.");
        }
        return filter(t -> !t.getDate().isBefore(from) && !t.getDate().isAfter(to));
    }

    /** 메모 또는 카테고리에 키워드가 포함된 내역. */
    public List<Transaction> searchByKeyword(String keyword) throws InvalidInputException {
        if (keyword == null || keyword.isBlank()) {
            throw new InvalidInputException("검색어를 입력하세요.");
        }
        String k = keyword.trim().toLowerCase();
        return filter(t -> t.getMemo().toLowerCase().contains(k)
                || t.getCategory().toLowerCase().contains(k));
    }

    public List<Transaction> getByMonth(YearMonth month) {
        return filter(t -> YearMonth.from(t.getDate()).equals(month));
    }

    private List<Transaction> filter(Predicate<Transaction> condition) {
        return getAll().stream().filter(condition).collect(Collectors.toList());
    }

    /** 사용 중인 카테고리 목록(가나다순, 중복 없음). type이 null이면 전체. */
    public Set<String> getCategories(TransactionType type) {
        Set<String> result = new TreeSet<>();
        for (Transaction t : transactions) {
            if (type == null || t.getType() == type) {
                result.add(t.getCategory());
            }
        }
        return result;
    }

    // ===================== 통계 =====================

    /** 특정 월의 수입·지출 합계. */
    public MonthlySummary getMonthlySummary(YearMonth month) {
        MonthlySummary summary = new MonthlySummary(month);
        for (Transaction t : transactions) {
            if (YearMonth.from(t.getDate()).equals(month)) {
                summary.add(t);
            }
        }
        return summary;
    }

    /** 데이터가 있는 모든 월의 합계 (월 오름차순). */
    public Map<YearMonth, MonthlySummary> getMonthlyTrend() {
        Map<YearMonth, MonthlySummary> result = new TreeMap<>();
        for (Transaction t : transactions) {
            YearMonth ym = YearMonth.from(t.getDate());
            result.computeIfAbsent(ym, MonthlySummary::new).add(t);
        }
        return result;
    }

    /**
     * 카테고리별 합계를 금액이 큰 순서로 돌려준다.
     * @param month null이면 전체 기간
     */
    public Map<String, Long> getCategoryTotals(YearMonth month, TransactionType type) {
        Map<String, Long> sums = new HashMap<>();
        for (Transaction t : transactions) {
            if (t.getType() == type && (month == null || YearMonth.from(t.getDate()).equals(month))) {
                sums.merge(t.getCategory(), t.getAmount(), Long::sum);
            }
        }
        return sortByValueDesc(sums);
    }

    /** 결제 수단별 지출 합계 (금액 큰 순). */
    public Map<PaymentMethod, Long> getPaymentTotals(YearMonth month) {
        Map<PaymentMethod, Long> sums = new HashMap<>();
        for (Transaction t : transactions) {
            if (t instanceof Expense && (month == null || YearMonth.from(t.getDate()).equals(month))) {
                sums.merge(((Expense) t).getPaymentMethod(), t.getAmount(), Long::sum);
            }
        }
        return sortByValueDesc(sums);
    }

    /** 전체 기간 잔액 (총수입 - 총지출). */
    public long getTotalBalance() {
        long sum = 0;
        for (Transaction t : transactions) {
            sum += t.getSignedAmount();
        }
        return sum;
    }

    private static <K> Map<K, Long> sortByValueDesc(Map<K, Long> map) {
        List<Map.Entry<K, Long>> entries = new ArrayList<>(map.entrySet());
        entries.sort(Map.Entry.<K, Long>comparingByValue().reversed());
        Map<K, Long> sorted = new LinkedHashMap<>();
        for (Map.Entry<K, Long> e : entries) {
            sorted.put(e.getKey(), e.getValue());
        }
        return sorted;
    }
}

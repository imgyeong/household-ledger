package ledger.model;

import ledger.exception.InvalidInputException;

import java.time.LocalDate;
import java.util.Objects;

/**
 * 수입·지출 내역 한 건을 나타내는 추상 클래스.
 * 공통 필드(번호, 날짜, 카테고리, 금액, 메모)와 검증 로직을 가지고,
 * 종류별 차이는 하위 클래스({@link Income}, {@link Expense})가 구현한다.
 */
public abstract class Transaction implements Comparable<Transaction> {
    /** 한 건에 입력할 수 있는 최대 금액 (1조 원). */
    public static final long MAX_AMOUNT = 1_000_000_000_000L;
    public static final int MAX_CATEGORY_LENGTH = 20;
    public static final int MAX_MEMO_LENGTH = 100;

    private final int id;
    private LocalDate date;
    private String category;
    private long amount;
    private String memo;

    protected Transaction(int id, LocalDate date, String category, long amount, String memo)
            throws InvalidInputException {
        if (id <= 0) {
            throw new InvalidInputException("거래 번호는 1 이상이어야 합니다: " + id);
        }
        this.id = id;
        setDate(date);
        setCategory(category);
        setAmount(amount);
        setMemo(memo);
    }

    /** 이 거래의 종류. 하위 클래스가 결정한다. */
    public abstract TransactionType getType();

    /** 종류별 부가 정보(예: 지출의 결제 수단). 없으면 빈 문자열. */
    public abstract String getDetail();

    /** 수입은 +금액, 지출은 -금액. 잔액 계산에 사용한다. */
    public long getSignedAmount() {
        return getType().getSign() * amount;
    }

    // ---------- getter / setter (setter에서 입력값 검증) ----------

    public int getId() {
        return id;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) throws InvalidInputException {
        if (date == null) {
            throw new InvalidInputException("날짜를 입력해야 합니다.");
        }
        this.date = date;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) throws InvalidInputException {
        String c = category == null ? "" : category.trim();
        if (c.isEmpty()) {
            throw new InvalidInputException("카테고리를 입력해야 합니다.");
        }
        if (c.length() > MAX_CATEGORY_LENGTH) {
            throw new InvalidInputException("카테고리는 " + MAX_CATEGORY_LENGTH + "자 이하로 입력하세요.");
        }
        this.category = c;
    }

    public long getAmount() {
        return amount;
    }

    public void setAmount(long amount) throws InvalidInputException {
        if (amount <= 0) {
            throw new InvalidInputException("금액은 0보다 커야 합니다.");
        }
        if (amount > MAX_AMOUNT) {
            throw new InvalidInputException("금액이 너무 큽니다. (최대 1조 원)");
        }
        this.amount = amount;
    }

    public String getMemo() {
        return memo;
    }

    public void setMemo(String memo) throws InvalidInputException {
        String m = memo == null ? "" : memo.trim();
        if (m.length() > MAX_MEMO_LENGTH) {
            throw new InvalidInputException("메모는 " + MAX_MEMO_LENGTH + "자 이하로 입력하세요.");
        }
        this.memo = m;
    }

    /** 날짜순, 같은 날짜면 번호순으로 정렬한다. */
    @Override
    public int compareTo(Transaction other) {
        int c = date.compareTo(other.date);
        return c != 0 ? c : Integer.compare(id, other.id);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Transaction)) return false;
        return id == ((Transaction) o).id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("#%d %s %s %s %,d원 %s", id, date, getType().getLabel(), category, amount, memo);
    }
}

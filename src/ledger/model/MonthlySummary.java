package ledger.model;

import java.time.YearMonth;

/** 한 달의 수입·지출 합계와 거래 건수를 담는 값 객체. */
public class MonthlySummary {
    private final YearMonth month;
    private long totalIncome;
    private long totalExpense;
    private int incomeCount;
    private int expenseCount;

    public MonthlySummary(YearMonth month) {
        this.month = month;
    }

    /** 거래 한 건을 합계에 반영한다. */
    public void add(Transaction t) {
        if (t.getType() == TransactionType.INCOME) {
            totalIncome += t.getAmount();
            incomeCount++;
        } else {
            totalExpense += t.getAmount();
            expenseCount++;
        }
    }

    public YearMonth getMonth() {
        return month;
    }

    public long getTotalIncome() {
        return totalIncome;
    }

    public long getTotalExpense() {
        return totalExpense;
    }

    /** 수입 - 지출 (음수면 적자). */
    public long getBalance() {
        return totalIncome - totalExpense;
    }

    public int getIncomeCount() {
        return incomeCount;
    }

    public int getExpenseCount() {
        return expenseCount;
    }

    public int getTotalCount() {
        return incomeCount + expenseCount;
    }

    /** 수입 대비 지출 비율(%). 수입이 없으면 -1. */
    public double getSpendingRate() {
        return totalIncome == 0 ? -1 : totalExpense * 100.0 / totalIncome;
    }
}

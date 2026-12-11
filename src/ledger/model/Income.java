package ledger.model;

import ledger.exception.InvalidInputException;

import java.time.LocalDate;

/** 수입 내역. */
public class Income extends Transaction {

    public Income(int id, LocalDate date, String category, long amount, String memo)
            throws InvalidInputException {
        super(id, date, category, amount, memo);
    }

    @Override
    public TransactionType getType() {
        return TransactionType.INCOME;
    }

    @Override
    public String getDetail() {
        return "";
    }
}

package ledger.model;

import ledger.exception.InvalidInputException;

import java.time.LocalDate;

/** 거래 종류에 맞는 하위 클래스 객체를 만들어 주는 팩토리. */
public final class TransactionFactory {
    private TransactionFactory() {
    }

    public static Transaction create(int id, TransactionType type, LocalDate date, String category,
                                     long amount, String memo, PaymentMethod payment)
            throws InvalidInputException {
        if (type == null) {
            throw new InvalidInputException("거래 종류를 지정해야 합니다.");
        }
        switch (type) {
            case INCOME:
                return new Income(id, date, category, amount, memo);
            case EXPENSE:
                return new Expense(id, date, category, amount, memo,
                        payment == null ? PaymentMethod.CARD : payment);
            default:
                throw new InvalidInputException("지원하지 않는 거래 종류: " + type);
        }
    }
}

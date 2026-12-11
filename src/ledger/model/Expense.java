package ledger.model;

import ledger.exception.InvalidInputException;

import java.time.LocalDate;

/** 지출 내역. 수입과 달리 결제 수단 정보를 추가로 가진다. */
public class Expense extends Transaction {
    private PaymentMethod paymentMethod;

    public Expense(int id, LocalDate date, String category, long amount, String memo,
                   PaymentMethod paymentMethod) throws InvalidInputException {
        super(id, date, category, amount, memo);
        setPaymentMethod(paymentMethod);
    }

    @Override
    public TransactionType getType() {
        return TransactionType.EXPENSE;
    }

    @Override
    public String getDetail() {
        return paymentMethod.getLabel();
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) throws InvalidInputException {
        if (paymentMethod == null) {
            throw new InvalidInputException("결제 수단을 선택해야 합니다.");
        }
        this.paymentMethod = paymentMethod;
    }
}

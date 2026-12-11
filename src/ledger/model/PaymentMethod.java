package ledger.model;

import ledger.exception.InvalidInputException;

/** 지출 결제 수단. */
public enum PaymentMethod {
    CASH("현금"),
    CARD("카드"),
    TRANSFER("계좌이체");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static PaymentMethod parse(String text) throws InvalidInputException {
        if (text != null) {
            String t = text.trim();
            for (PaymentMethod m : values()) {
                if (m.name().equalsIgnoreCase(t) || m.label.equals(t)) {
                    return m;
                }
            }
        }
        throw new InvalidInputException("알 수 없는 결제 수단: " + text);
    }
}

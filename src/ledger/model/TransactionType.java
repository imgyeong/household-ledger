package ledger.model;

import ledger.exception.InvalidInputException;

/** 거래 종류(수입/지출). 부호(sign)를 이용해 합계 계산을 단순하게 만든다. */
public enum TransactionType {
    INCOME("수입", "+", 1),
    EXPENSE("지출", "-", -1);

    private final String label;
    private final String symbol;
    private final int sign;

    TransactionType(String label, String symbol, int sign) {
        this.label = label;
        this.symbol = symbol;
        this.sign = sign;
    }

    public String getLabel() {
        return label;
    }

    public String getSymbol() {
        return symbol;
    }

    public int getSign() {
        return sign;
    }

    /** CSV 등에 저장된 문자열(INCOME/EXPENSE 또는 수입/지출)을 enum으로 바꾼다. */
    public static TransactionType parse(String text) throws InvalidInputException {
        if (text != null) {
            String t = text.trim();
            for (TransactionType type : values()) {
                if (type.name().equalsIgnoreCase(t) || type.label.equals(t)) {
                    return type;
                }
            }
        }
        throw new InvalidInputException("알 수 없는 거래 종류: " + text);
    }
}

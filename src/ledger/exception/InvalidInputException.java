package ledger.exception;

/** 금액·날짜·카테고리 등 입력값이 규칙에 맞지 않을 때 발생한다. */
public class InvalidInputException extends LedgerException {
    public InvalidInputException(String message) {
        super(message);
    }
}

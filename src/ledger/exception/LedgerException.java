package ledger.exception;

/**
 * 가계부 프로그램에서 발생하는 모든 사용자 정의 예외의 상위 클래스.
 * 검사 예외(checked exception)로 두어 호출하는 쪽이 반드시 처리하도록 한다.
 */
public class LedgerException extends Exception {
    public LedgerException(String message) {
        super(message);
    }

    public LedgerException(String message, Throwable cause) {
        super(message, cause);
    }
}

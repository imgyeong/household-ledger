package ledger.exception;

/** 파일 저장·불러오기 중 입출력 오류가 발생했을 때 사용한다. */
public class StorageException extends LedgerException {
    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}

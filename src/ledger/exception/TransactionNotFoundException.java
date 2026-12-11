package ledger.exception;

/** 존재하지 않는 거래 번호로 조회·수정·삭제를 시도할 때 발생한다. */
public class TransactionNotFoundException extends LedgerException {
    private final int id;

    public TransactionNotFoundException(int id) {
        super(id + "번 내역을 찾을 수 없습니다.");
        this.id = id;
    }

    public int getId() {
        return id;
    }
}

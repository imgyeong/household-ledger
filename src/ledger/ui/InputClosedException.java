package ledger.ui;

/** 입력 스트림이 끝났을 때(Ctrl+D / Ctrl+Z) 프로그램을 정상 종료하기 위한 신호. */
public class InputClosedException extends RuntimeException {
    public InputClosedException() {
        super("입력이 종료되었습니다.");
    }
}

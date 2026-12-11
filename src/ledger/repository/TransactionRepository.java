package ledger.repository;

import ledger.exception.StorageException;
import ledger.model.Transaction;

import java.util.List;

/**
 * 거래 내역을 영구 저장소에 저장하고 불러오는 역할의 인터페이스.
 * 서비스 계층은 이 인터페이스에만 의존하므로, CSV 파일 대신 다른 저장 방식(메모리, DB 등)으로
 * 쉽게 바꿀 수 있다.
 */
public interface TransactionRepository {

    /** 저장된 모든 거래를 불러온다. 저장된 것이 없으면 빈 리스트를 돌려준다. */
    List<Transaction> loadAll() throws StorageException;

    /** 전달된 거래 목록 전체를 저장한다(덮어쓰기). */
    void saveAll(List<Transaction> transactions) throws StorageException;

    /** 마지막 불러오기에서 건너뛴 손상된 데이터에 대한 경고 메시지. */
    List<String> getLoadWarnings();
}

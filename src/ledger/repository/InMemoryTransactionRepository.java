package ledger.repository;

import ledger.model.Transaction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 파일을 쓰지 않고 메모리에만 보관하는 저장소. 테스트용으로 사용한다. */
public class InMemoryTransactionRepository implements TransactionRepository {
    private final List<Transaction> storage = new ArrayList<>();
    private int saveCount;

    @Override
    public List<Transaction> loadAll() {
        return new ArrayList<>(storage);
    }

    @Override
    public void saveAll(List<Transaction> transactions) {
        storage.clear();
        storage.addAll(transactions);
        saveCount++;
    }

    @Override
    public List<String> getLoadWarnings() {
        return Collections.emptyList();
    }

    public int getSaveCount() {
        return saveCount;
    }
}

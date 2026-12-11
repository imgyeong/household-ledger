package ledger;

import ledger.exception.StorageException;
import ledger.repository.CsvTransactionRepository;
import ledger.service.LedgerService;
import ledger.ui.ConsoleUI;
import ledger.ui.InputReader;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * 프로그램 시작점.
 * 사용법: java -cp out ledger.Main [데이터파일경로]
 * 경로를 생략하면 data/ledger.csv 를 사용한다.
 */
public class Main {
    public static final String DEFAULT_DATA_FILE = "data/ledger.csv";

    public static void main(String[] args) {
        Path dataFile = Paths.get(args.length > 0 ? args[0] : DEFAULT_DATA_FILE);
        CsvTransactionRepository repository = new CsvTransactionRepository(dataFile);
        LedgerService service = new LedgerService(repository);

        try {
            List<String> warnings = service.load();
            System.out.println("데이터 파일: " + dataFile.toAbsolutePath());
            if (!warnings.isEmpty()) {
                System.out.println("[경고] 손상된 데이터 " + warnings.size() + "줄을 제외하고 불러왔습니다.");
                for (String w : warnings) {
                    System.out.println("  - " + w);
                }
            }
        } catch (StorageException e) {
            System.out.println("[오류] " + e.getMessage());
            System.out.println("파일 경로와 읽기 권한을 확인한 뒤 다시 실행하세요.");
            System.exit(1);
            return;
        }

        InputReader input = new InputReader(System.in, System.out);
        new ConsoleUI(service, input, System.out).run();
    }
}

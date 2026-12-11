package ledger.repository;

import ledger.exception.InvalidInputException;
import ledger.exception.StorageException;
import ledger.model.Expense;
import ledger.model.PaymentMethod;
import ledger.model.Transaction;
import ledger.model.TransactionFactory;
import ledger.model.TransactionType;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 거래 내역을 UTF-8 CSV 파일로 저장·불러오는 저장소.
 *
 * <pre>
 * id,date,type,category,amount,payment,memo
 * 1,2026-12-01,INCOME,월급,3000000,,12월 급여
 * 2,2026-12-02,EXPENSE,식비,12000,CARD,"점심, 동료와"
 * </pre>
 * 메모에 쉼표·따옴표가 있으면 큰따옴표로 감싸 저장한다(RFC 4180 방식).
 * 손상된 줄은 프로그램을 멈추지 않고 건너뛰며, 경고로 알려 준다.
 */
public class CsvTransactionRepository implements TransactionRepository {
    public static final String HEADER = "id,date,type,category,amount,payment,memo";
    private static final int COLUMN_COUNT = 7;

    private final Path file;
    private final List<String> warnings = new ArrayList<>();

    public CsvTransactionRepository(Path file) {
        this.file = file;
    }

    public Path getFile() {
        return file;
    }

    @Override
    public List<Transaction> loadAll() throws StorageException {
        warnings.clear();
        List<Transaction> result = new ArrayList<>();
        if (!Files.exists(file)) {
            return result; // 처음 실행: 빈 가계부로 시작
        }
        Set<Integer> seenIds = new HashSet<>();
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            int lineNo = 0;
            while ((line = reader.readLine()) != null) {
                lineNo++;
                if (lineNo == 1 && line.startsWith("﻿")) {
                    line = line.substring(1); // 엑셀 등에서 붙인 BOM 제거
                }
                if (line.isBlank() || (lineNo == 1 && line.startsWith("id,"))) {
                    continue; // 빈 줄, 헤더 건너뛰기
                }
                try {
                    Transaction t = parseLine(line);
                    if (!seenIds.add(t.getId())) {
                        throw new InvalidInputException("중복된 번호 " + t.getId());
                    }
                    result.add(t);
                } catch (InvalidInputException e) {
                    warnings.add(lineNo + "번째 줄을 건너뜀 (" + e.getMessage() + ")");
                }
            }
        } catch (IOException e) {
            throw new StorageException("파일을 읽을 수 없습니다: " + file, e);
        }
        return result;
    }

    @Override
    public void saveAll(List<Transaction> transactions) throws StorageException {
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            // 임시 파일에 먼저 쓴 뒤 교체 → 저장 도중 오류가 나도 기존 파일이 깨지지 않음
            Path temp = Files.createTempFile(parent, "ledger", ".tmp");
            try (BufferedWriter writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                writer.write(HEADER);
                writer.newLine();
                for (Transaction t : transactions) {
                    writer.write(toLine(t));
                    writer.newLine();
                }
            }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new StorageException("파일에 저장할 수 없습니다: " + file, e);
        }
    }

    @Override
    public List<String> getLoadWarnings() {
        return new ArrayList<>(warnings);
    }

    // ---------- 변환 ----------

    static String toLine(Transaction t) {
        String payment = t instanceof Expense ? ((Expense) t).getPaymentMethod().name() : "";
        return String.join(",",
                String.valueOf(t.getId()),
                t.getDate().toString(),
                t.getType().name(),
                escape(t.getCategory()),
                String.valueOf(t.getAmount()),
                payment,
                escape(t.getMemo()));
    }

    static Transaction parseLine(String line) throws InvalidInputException {
        List<String> cols = splitCsv(line);
        if (cols.size() != COLUMN_COUNT) {
            throw new InvalidInputException("열 개수 " + cols.size() + "개, " + COLUMN_COUNT + "개 필요");
        }
        try {
            int id = Integer.parseInt(cols.get(0).trim());
            LocalDate date = LocalDate.parse(cols.get(1).trim());
            TransactionType type = TransactionType.parse(cols.get(2));
            String category = cols.get(3);
            long amount = Long.parseLong(cols.get(4).trim());
            String paymentText = cols.get(5).trim();
            PaymentMethod payment = paymentText.isEmpty() ? null : PaymentMethod.parse(paymentText);
            return TransactionFactory.create(id, type, date, category, amount, cols.get(6), payment);
        } catch (NumberFormatException e) {
            throw new InvalidInputException("숫자 형식 오류");
        } catch (DateTimeParseException e) {
            throw new InvalidInputException("날짜 형식 오류");
        }
    }

    /** 쉼표, 큰따옴표, 줄바꿈이 있으면 큰따옴표로 감싸고 내부 따옴표는 두 번 쓴다. */
    static String escape(String value) {
        String v = value == null ? "" : value.replace("\r", " ").replace("\n", " ");
        if (v.contains(",") || v.contains("\"")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    /** 큰따옴표로 감싼 필드를 고려하여 CSV 한 줄을 나눈다. */
    static List<String> splitCsv(String line) throws InvalidInputException {
        List<String> result = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        cur.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    cur.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                result.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        if (inQuotes) {
            throw new InvalidInputException("닫히지 않은 따옴표");
        }
        result.add(cur.toString());
        return result;
    }
}

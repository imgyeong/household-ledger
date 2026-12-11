package ledger.ui;

import ledger.model.PaymentMethod;

import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * 콘솔 입력을 받아 원하는 형식으로 변환한다.
 * 잘못된 값을 입력하면 오류를 알려 주고 올바른 값이 들어올 때까지 다시 묻는다.
 */
public class InputReader {
    private final Scanner scanner;
    private final PrintStream out;

    public InputReader(InputStream in, PrintStream out) {
        this.scanner = new Scanner(in, consoleCharset());
        this.out = out;
    }

    /**
     * 콘솔 입력 인코딩. Windows(한글: MS949)와 macOS/Linux(UTF-8) 모두에서
     * 한글 입력이 깨지지 않도록 운영체제 기본 인코딩을 사용한다.
     */
    private static Charset consoleCharset() {
        for (String key : new String[]{"stdin.encoding", "native.encoding"}) {
            String name = System.getProperty(key);
            if (name != null && Charset.isSupported(name)) {
                return Charset.forName(name);
            }
        }
        return Charset.defaultCharset();
    }

    /** 한 줄을 읽는다(앞뒤 공백 제거). 입력이 끝나면 InputClosedException. */
    public String readLine(String prompt) {
        out.print(prompt);
        out.flush();
        try {
            return scanner.nextLine().trim();
        } catch (NoSuchElementException e) {
            throw new InputClosedException();
        }
    }

    public String readNonEmpty(String prompt) {
        while (true) {
            String s = readLine(prompt);
            if (!s.isEmpty()) {
                return s;
            }
            error("값을 입력해야 합니다.");
        }
    }

    public int readInt(String prompt, int min, int max) {
        while (true) {
            String s = readLine(prompt);
            try {
                int v = Integer.parseInt(s);
                if (v >= min && v <= max) {
                    return v;
                }
                error(min + " ~ " + max + " 사이의 숫자를 입력하세요.");
            } catch (NumberFormatException e) {
                error("숫자를 입력하세요.");
            }
        }
    }

    /** 양의 정수 번호를 입력받는다. */
    public int readId(String prompt) {
        return readInt(prompt, 1, Integer.MAX_VALUE);
    }

    /** 금액 입력. "12,000" 처럼 쉼표나 "원"을 붙여도 허용한다. allowBlank이면 빈 입력 시 null. */
    public Long readAmount(String prompt, boolean allowBlank) {
        while (true) {
            String s = readLine(prompt);
            if (s.isEmpty() && allowBlank) {
                return null;
            }
            try {
                long v = parseAmount(s);
                if (v > 0) {
                    return v;
                }
                error("금액은 0보다 커야 합니다.");
            } catch (NumberFormatException e) {
                error("금액은 숫자로 입력하세요. (예: 12000 또는 12,000)");
            }
        }
    }

    static long parseAmount(String s) {
        String cleaned = s.replace(",", "").replace("원", "").trim();
        if (cleaned.isEmpty()) {
            throw new NumberFormatException("empty");
        }
        return Long.parseLong(cleaned);
    }

    /** 날짜(yyyy-MM-dd) 입력. 빈 입력이면 defaultValue(예: 오늘, 또는 수정 시 null). */
    public LocalDate readDate(String prompt, LocalDate defaultValue) {
        while (true) {
            String s = readLine(prompt);
            if (s.isEmpty()) {
                return defaultValue;
            }
            try {
                return parseDate(s);
            } catch (DateTimeParseException e) {
                error("날짜 형식이 올바르지 않습니다. (예: 2026-12-11 또는 20261211)");
            }
        }
    }

    /** 2026-12-11, 2026.12.11, 2026/12/11, 20261211 형식을 모두 허용한다. */
    static LocalDate parseDate(String s) {
        String t = s.trim().replace('.', '-').replace('/', '-');
        if (t.matches("\\d{8}")) {
            t = t.substring(0, 4) + "-" + t.substring(4, 6) + "-" + t.substring(6);
        }
        String[] p = t.split("-");
        if (p.length == 3) {
            t = String.format("%s-%2s-%2s", p[0], p[1], p[2]).replace(' ', '0');
        }
        return LocalDate.parse(t);
    }

    /** 연월(yyyy-MM) 입력. 빈 입력이면 defaultValue. */
    public YearMonth readYearMonth(String prompt, YearMonth defaultValue) {
        while (true) {
            String s = readLine(prompt);
            if (s.isEmpty()) {
                return defaultValue;
            }
            try {
                String t = s.replace('.', '-').replace('/', '-');
                if (t.matches("\\d{4}-\\d")) {
                    t = t.substring(0, 5) + "0" + t.substring(5);
                }
                return YearMonth.parse(t);
            } catch (DateTimeParseException e) {
                error("연월 형식이 올바르지 않습니다. (예: 2026-12)");
            }
        }
    }

    /** 결제 수단 선택. allowBlank이면 빈 입력 시 null(기존 값 유지). */
    public PaymentMethod readPaymentMethod(String prompt, boolean allowBlank) {
        PaymentMethod[] methods = PaymentMethod.values();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < methods.length; i++) {
            sb.append(i + 1).append(") ").append(methods[i].getLabel()).append("  ");
        }
        out.println("   " + sb.toString().trim());
        while (true) {
            String s = readLine(prompt);
            if (s.isEmpty() && allowBlank) {
                return null;
            }
            try {
                int n = Integer.parseInt(s);
                if (n >= 1 && n <= methods.length) {
                    return methods[n - 1];
                }
            } catch (NumberFormatException ignored) {
                // 아래에서 안내
            }
            error("1 ~ " + methods.length + " 중에서 선택하세요.");
        }
    }

    public boolean confirm(String prompt) {
        while (true) {
            String s = readLine(prompt + " (y/n): ").toLowerCase();
            if (s.equals("y") || s.equals("yes") || s.equals("예") || s.equals("ㅛ")) {
                return true;
            }
            if (s.equals("n") || s.equals("no") || s.equals("아니오") || s.equals("ㅜ")) {
                return false;
            }
            error("y 또는 n을 입력하세요.");
        }
    }

    private void error(String message) {
        out.println("   [!] " + message);
    }
}

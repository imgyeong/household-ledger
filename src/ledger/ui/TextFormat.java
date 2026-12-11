package ledger.ui;

/**
 * 콘솔 표 출력을 위한 문자열 도우미.
 * 한글은 화면에서 영문 2칸을 차지하므로 String.format의 폭 지정만으로는 줄이 맞지 않는다.
 * 그래서 화면 폭(display width)을 직접 계산해 맞춘다.
 */
public final class TextFormat {
    private TextFormat() {
    }

    public static int displayWidth(String s) {
        int w = 0;
        for (int i = 0; i < s.length(); i++) {
            w += isWide(s.charAt(i)) ? 2 : 1;
        }
        return w;
    }

    private static boolean isWide(char c) {
        return (c >= 0x1100 && c <= 0x115F)    // 한글 자모
                || (c >= 0x2E80 && c <= 0xA4CF) // CJK, 한글 호환 자모
                || (c >= 0xAC00 && c <= 0xD7A3) // 한글 음절
                || (c >= 0xF900 && c <= 0xFAFF)
                || (c >= 0xFF00 && c <= 0xFF60) // 전각 문자
                || (c >= 0xFFE0 && c <= 0xFFE6);
    }

    /** 화면 폭 기준으로 자르고 오른쪽을 공백으로 채운다. */
    public static String padRight(String s, int width) {
        String t = truncate(s, width);
        return t + " ".repeat(Math.max(0, width - displayWidth(t)));
    }

    /** 화면 폭 기준으로 왼쪽을 공백으로 채운다(숫자 오른쪽 정렬용). */
    public static String padLeft(String s, int width) {
        String t = truncate(s, width);
        return " ".repeat(Math.max(0, width - displayWidth(t))) + t;
    }

    public static String truncate(String s, int width) {
        if (displayWidth(s) <= width) {
            return s;
        }
        StringBuilder sb = new StringBuilder();
        int w = 0;
        for (int i = 0; i < s.length(); i++) {
            int cw = isWide(s.charAt(i)) ? 2 : 1;
            if (w + cw > width - 2) {
                break;
            }
            sb.append(s.charAt(i));
            w += cw;
        }
        return sb + "..";
    }

    public static String won(long amount) {
        return String.format("%,d원", amount);
    }

    /** 비율(0~1)을 길이 maxLen의 막대 그래프로 표현한다. */
    public static String bar(double ratio, int maxLen) {
        int n = (int) Math.round(Math.max(0, Math.min(1, ratio)) * maxLen);
        if (n == 0 && ratio > 0) {
            n = 1;
        }
        return "#".repeat(n) + ".".repeat(maxLen - n);
    }

    public static String line(int width) {
        return "-".repeat(width);
    }
}

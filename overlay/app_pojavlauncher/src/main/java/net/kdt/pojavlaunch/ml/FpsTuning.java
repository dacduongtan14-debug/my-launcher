package net.kdt.pojavlaunch.ml;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Phần tính toán của nút Tăng FPS: đổi gì trong options.txt và trả lại như cũ ra sao.
 * Không dùng lớp Android nào nên chạy thử được ngay trên máy tính.
 */
public final class FpsTuning {
    public static final int TARGET_FPS = 120;

    static final String OPTIONS_FILE = "options.txt";
    /** Giá trị cũ của những dòng đã đổi. Dòng không có dấu ':' nghĩa là lúc đầu chưa có. */
    static final String BACKUP_FILE = "ml_fps_backup.txt";

    public enum Preset {
        BALANCED(720, 8, 1, 1),
        MAX(540, 5, 2, 0);

        /** Cạnh ngắn của khung hình game muốn đạt, tính bằng điểm ảnh. */
        final int shortSide;
        /** Tầm nhìn và tầm mô phỏng, tính bằng chunk. */
        final int distance;
        /** 0 = đầy đủ, 1 = giảm, 2 = ít nhất. */
        final int particles;
        final int biomeBlend;

        Preset(int shortSide, int distance, int particles, int biomeBlend) {
            this.shortSide = shortSide;
            this.distance = distance;
            this.particles = particles;
            this.biomeBlend = biomeBlend;
        }
    }

    private FpsTuning() {}

    /**
     * Tỉ lệ độ phân giải (%) theo bước 5 giống thanh trượt trong Cài đặt.
     * Không bao giờ cao hơn mức người chơi đang dùng.
     */
    public static int resolutionPercent(Preset preset, int screenShortSide, int currentPercent) {
        if (screenShortSide <= 0) return currentPercent;
        int percent = (int) Math.ceil(100.0 * preset.shortSide / screenShortSide / 5) * 5;
        return Math.min(Math.max(25, Math.min(100, percent)), currentPercent);
    }

    /** Ghi mức đã chọn vào thư mục game. Đổi mức khác thì tính lại từ cài đặt của người chơi. */
    public static void apply(File gameDir, Preset preset) throws IOException {
        File options = new File(gameDir, OPTIONS_FILE);
        File backup = new File(gameDir, BACKUP_FILE);
        Map<String, String> originals = readBackup(backup);
        List<String> lines = rewrite(readLines(options), originals);
        Map<String, String> before = parse(lines);
        Map<String, String> changes = plan(preset, before);

        for (Map.Entry<String, String> change : changes.entrySet()) {
            String key = change.getKey();
            String old = before.get(key);
            if (!originals.containsKey(key) && !change.getValue().equals(old)) originals.put(key, old);
        }
        // Ghi bản lưu trước, lỡ lỗi giữa chừng thì vẫn trả lại được.
        if (!originals.isEmpty()) writeLines(backup, backupLines(originals));
        writeLines(options, rewrite(lines, changes));
    }

    public static boolean hasBackup(File gameDir) {
        return new File(gameDir, BACKUP_FILE).isFile();
    }

    /** Trả những dòng đã đổi về như cũ, các cài đặt khác giữ nguyên. */
    public static void restore(File gameDir) throws IOException {
        File backup = new File(gameDir, BACKUP_FILE);
        if (!backup.isFile()) return;
        File options = new File(gameDir, OPTIONS_FILE);
        writeLines(options, rewrite(readLines(options), readBackup(backup)));
        if (!backup.delete()) throw new IOException("Không xóa được " + backup.getName());
    }

    /** Dòng nào cần đổi. Chỉ làm game nhẹ đi, không bao giờ nặng thêm. */
    static Map<String, String> plan(Preset preset, Map<String, String> now) {
        Map<String, String> changes = new LinkedHashMap<>();
        changes.put("enableVsync", "false");
        changes.put("maxFps", String.valueOf(TARGET_FPS));
        // Số cuối là mặc định của game, dùng khi file chưa ghi dòng đó.
        changes.put("renderDistance", atMost(now, "renderDistance", preset.distance, 12));
        changes.put("simulationDistance", atMost(now, "simulationDistance", preset.distance, 12));
        changes.put("particles",
                String.valueOf(Math.max(number(now, "particles", 0), preset.particles)));
        changes.put("entityShadows", "false");
        changes.put("biomeBlendRadius", atMost(now, "biomeBlendRadius", preset.biomeBlend, 2));
        boolean noClouds = preset == Preset.MAX || "false".equals(text(now, "renderClouds"));
        changes.put("renderClouds", noClouds ? "false" : "fast");

        // Đồ họa "Nhanh". Mỗi đời Minecraft đọc một tên khác nhau, tên lạ thì game bỏ qua.
        changes.put("fancyGraphics", "false");   // 1.15 trở xuống
        changes.put("graphicsMode", "0");        // 1.16 đến 1.21.10
        changes.put("graphicsPreset", "custom"); // ba dòng này: 1.21.11 trở lên
        changes.put("cutoutLeaves", "false");
        changes.put("improvedTransparency", "false");

        if (preset == Preset.MAX) {
            changes.put("ao", "false");
            changes.put("mipmapLevels", "0");
            changes.put("entityDistanceScaling",
                    String.valueOf(Math.min(decimal(now, "entityDistanceScaling", 1), 0.75)));
            changes.put("weatherRadius", atMost(now, "weatherRadius", 5, 10));
        }
        return changes;
    }

    static Map<String, String> parse(List<String> lines) {
        Map<String, String> values = new LinkedHashMap<>();
        for (String line : lines) {
            int colon = line.indexOf(':');
            if (colon >= 0) values.put(line.substring(0, colon), line.substring(colon + 1));
        }
        return values;
    }

    /** Sửa các dòng theo changes, giá trị null là bỏ dòng đó. Dòng khác giữ nguyên chỗ. */
    static List<String> rewrite(List<String> lines, Map<String, String> changes) {
        List<String> result = new ArrayList<>(lines.size() + changes.size());
        Set<String> done = new HashSet<>();
        for (String line : lines) {
            int colon = line.indexOf(':');
            String key = colon >= 0 ? line.substring(0, colon) : null;
            if (key == null || !changes.containsKey(key)) result.add(line);
            else if (done.add(key) && changes.get(key) != null) result.add(key + ':' + changes.get(key));
        }
        for (Map.Entry<String, String> change : changes.entrySet()) {
            if (!done.contains(change.getKey()) && change.getValue() != null) {
                result.add(change.getKey() + ':' + change.getValue());
            }
        }
        return result;
    }

    private static Map<String, String> readBackup(File backup) throws IOException {
        Map<String, String> originals = new LinkedHashMap<>();
        for (String line : readLines(backup)) {
            int colon = line.indexOf(':');
            if (colon >= 0) originals.put(line.substring(0, colon), line.substring(colon + 1));
            else if (!line.isEmpty()) originals.put(line, null);
        }
        return originals;
    }

    private static List<String> backupLines(Map<String, String> originals) {
        List<String> lines = new ArrayList<>(originals.size());
        for (Map.Entry<String, String> entry : originals.entrySet()) {
            String old = entry.getValue();
            lines.add(old == null ? entry.getKey() : entry.getKey() + ':' + old);
        }
        return lines;
    }

    static List<String> readLines(File file) throws IOException {
        List<String> lines = new ArrayList<>();
        if (!file.exists()) return lines;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), "UTF-8"))) {
            for (String line; (line = reader.readLine()) != null; ) lines.add(line);
        }
        return lines;
    }

    /** Ghi ra file tạm rồi đổi tên, để mất điện giữa chừng cũng không hỏng file cũ. */
    private static void writeLines(File file, List<String> lines) throws IOException {
        File folder = file.getParentFile();
        if (folder != null && !folder.isDirectory() && !folder.mkdirs()) {
            throw new IOException("Không tạo được thư mục " + folder);
        }
        File temp = new File(file.getPath() + ".ml_tmp");
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(temp), "UTF-8")) {
            for (String line : lines) writer.append(line).append('\n');
        }
        if (!temp.renameTo(file)) {
            temp.delete();
            throw new IOException("Không ghi được " + file.getName());
        }
    }

    private static String text(Map<String, String> now, String key) {
        String value = now.get(key);
        return value == null ? null : value.replace("\"", "").trim();
    }

    private static int number(Map<String, String> now, String key, int fallback) {
        String value = text(now, key);
        if (value == null) return fallback;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double decimal(Map<String, String> now, String key, double fallback) {
        String value = text(now, key);
        if (value == null) return fallback;
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String atMost(Map<String, String> now, String key, int limit, int fallback) {
        return String.valueOf(Math.min(number(now, key, fallback), limit));
    }
}

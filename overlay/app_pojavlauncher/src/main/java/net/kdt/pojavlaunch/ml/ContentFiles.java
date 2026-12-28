package net.kdt.pojavlaunch.ml;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipFile;

/**
 * Phần xử lý file cho Mod, Shader và Gói tài nguyên.
 * Chỉ dùng Java thuần (không đụng tới Android) nên chạy thử được trên máy tính.
 */
public final class ContentFiles {
    /** Mod bị tắt được đổi tên thành ten.jar.disabled để game bỏ qua. */
    public static final String DISABLED = ".disabled";

    public enum Kind {
        MOD("mods", ".jar"),
        SHADER("shaderpacks", ".zip"),
        RESOURCE_PACK("resourcepacks", ".zip");

        public final String folder;
        public final String extension;

        Kind(String folder, String extension) {
            this.folder = folder;
            this.extension = extension;
        }
    }

    public enum Loader { NONE, OPTIFINE, FABRIC, QUILT, FORGE, NEOFORGE }

    public static final class Entry {
        public final File file;
        /** Tên hiển thị, không kèm đuôi .disabled */
        public final String name;
        public final boolean enabled;
        public final long size;

        Entry(File file, String name, boolean enabled) {
            this.file = file;
            this.name = name;
            this.enabled = enabled;
            this.size = file.length();
        }
    }

    /** File chép về không mở được như .jar/.zip, ví dụ tải chưa xong. */
    public static final class BrokenFileException extends IOException {
        BrokenFileException(Throwable cause) {
            super(cause.getMessage(), cause);
        }
    }

    private ContentFiles() {}

    /** Đổi tên do ứng dụng khác báo về thành tên file an toàn; null nếu không dùng được. */
    public static String safeName(String reported, Kind kind) {
        if (reported == null) return null;
        int slash = Math.max(reported.lastIndexOf('/'), reported.lastIndexOf('\\'));
        String name = reported.substring(slash + 1)
                .replaceAll("[\\x00-\\x1f\\x7f\"*:<>?|]", "_")
                .trim();
        if (name.startsWith(".") || name.length() <= kind.extension.length()) return null;
        return name.toLowerCase(Locale.ROOT).endsWith(kind.extension) ? name : null;
    }

    public static List<Entry> list(File folder, Kind kind) {
        List<Entry> entries = new ArrayList<>();
        File[] files = folder.listFiles();
        if (files == null) return entries;
        for (File file : files) {
            String name = file.getName();
            String lower = name.toLowerCase(Locale.ROOT);
            boolean enabled = lower.endsWith(kind.extension);
            boolean disabled = kind == Kind.MOD && lower.endsWith(kind.extension + DISABLED);
            if (!(enabled || disabled) || !file.isFile()) continue;
            String shown = disabled ? name.substring(0, name.length() - DISABLED.length()) : name;
            entries.add(new Entry(file, shown, enabled));
        }
        Collections.sort(entries, (a, b) -> a.name.compareToIgnoreCase(b.name));
        return entries;
    }

    /**
     * Chép dữ liệu vào folder/name. Ghi ra file tạm trước và kiểm tra xong mới đổi tên,
     * nên không bao giờ để lại file dở dang dưới tên thật.
     */
    public static File save(InputStream in, File folder, String name) throws IOException {
        if (!folder.isDirectory() && !folder.mkdirs() && !folder.isDirectory()) {
            throw new IOException("không tạo được thư mục " + folder.getName());
        }
        File temp = File.createTempFile("import", ".part", folder);
        boolean done = false;
        try {
            try (OutputStream out = new FileOutputStream(temp)) {
                byte[] buffer = new byte[65536];
                int read;
                while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
            }
            try {
                new ZipFile(temp).close();
            } catch (IOException e) {
                throw new BrokenFileException(e);
            }
            File target = new File(folder, name);
            if (!temp.renameTo(target)) throw new IOException("không lưu được " + name);
            done = true;
            return target;
        } finally {
            if (!done) temp.delete();
        }
    }

    /** Bật hoặc tắt một mod bằng cách đổi tên. Trả về file sau khi đổi. */
    public static File toggle(File mod) throws IOException {
        String name = mod.getName();
        boolean off = name.toLowerCase(Locale.ROOT).endsWith(DISABLED);
        String newName = off ? name.substring(0, name.length() - DISABLED.length()) : name + DISABLED;
        File target = new File(mod.getParentFile(), newName);
        if (target.exists() || !mod.renameTo(target)) {
            throw new IOException("không đổi được tên " + name);
        }
        return target;
    }

    /** Đoán loại phiên bản từ mã phiên bản, ví dụ fabric-loader-0.16.10-1.21.4. */
    public static Loader loaderOf(String versionId) {
        String id = versionId == null ? "" : versionId.toLowerCase(Locale.ROOT);
        if (id.contains("neoforge")) return Loader.NEOFORGE;
        if (id.contains("fabric")) return Loader.FABRIC;
        if (id.contains("quilt")) return Loader.QUILT;
        if (id.contains("forge") || id.contains("lwjgl3ify")) return Loader.FORGE;
        if (id.contains("optifine")) return Loader.OPTIFINE;
        return Loader.NONE;
    }

    public static boolean canLoadMods(Loader loader) {
        return loader != Loader.NONE && loader != Loader.OPTIFINE;
    }

    /** OptiFine cài thành phiên bản riêng, hoặc nằm trong thư mục mods của bản có trình nạp mod. */
    public static boolean hasOptiFine(Loader loader, File modsFolder) {
        if (loader == Loader.OPTIFINE) return true;
        if (!canLoadMods(loader)) return false;
        for (Entry mod : list(modsFolder, Kind.MOD)) {
            if (mod.enabled && mod.name.toLowerCase(Locale.ROOT).contains("optifine")) return true;
        }
        return false;
    }

    public static boolean anyNameContains(List<String> names, String part) {
        for (String name : names) {
            if (name.toLowerCase(Locale.ROOT).contains(part)) return true;
        }
        return false;
    }

    public static String sizeText(long bytes) {
        if (bytes < 1024 * 1024) return Math.max(1, Math.round(bytes / 1024.0)) + " KB";
        return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
    }
}

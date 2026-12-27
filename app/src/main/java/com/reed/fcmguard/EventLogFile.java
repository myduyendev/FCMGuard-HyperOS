package com.reed.fcmguard;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Event log storage: one line per entry, UTF-8. Append for the common path, rewrite via a
 * temp file. Never throws; called from one thread at a time (see {@link EventLog}).
 */
final class EventLogFile implements EventLog.Storage {
    private final File file;
    /** Whether the file ends with '\n' (or is empty); null when not known. */
    private Boolean endsWithNewline;

    EventLogFile(File file) {
        this.file = file;
    }

    @Override public List<String> load() {
        List<String> out = new ArrayList<>();
        if (!file.exists()) return out;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isEmpty()) out.add(line);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    @Override public void append(String line) {
        // A process killed mid-append can leave a last line without its '\n'.
        String text = (endsWithNewline() ? "" : "\n") + line + "\n";
        endsWithNewline = null; // unknown until the write is known to have completed
        try (OutputStream out = new FileOutputStream(file, true)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
            endsWithNewline = true;
        } catch (Throwable ignored) {
        }
    }

    @Override public boolean replace(List<String> lines) {
        File tmp = new File(file.getPath() + ".tmp");
        try (OutputStream out = new FileOutputStream(tmp, false)) {
            StringBuilder sb = new StringBuilder(lines.size() * 80);
            for (String line : lines) sb.append(line).append('\n');
            out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Throwable ignored) {
            tmp.delete();
            return false;
        }
        if (!tmp.renameTo(file)) {
            file.delete();
            if (!tmp.renameTo(file)) {
                endsWithNewline = null;
                return false;
            }
        }
        endsWithNewline = true;
        return true;
    }

    private boolean endsWithNewline() {
        if (endsWithNewline == null) {
            boolean ends = true;
            try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
                long length = raf.length();
                if (length > 0) {
                    raf.seek(length - 1);
                    ends = raf.read() == '\n';
                }
            } catch (Throwable ignored) {
                // Missing or unreadable: nothing to separate from.
            }
            endsWithNewline = ends;
        }
        return endsWithNewline;
    }
}

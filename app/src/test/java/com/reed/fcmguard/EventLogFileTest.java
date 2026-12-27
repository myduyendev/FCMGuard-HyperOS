package com.reed.fcmguard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class EventLogFileTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    @Test public void appendedLinesReadBackInOrder() throws IOException {
        EventLogFile file = new EventLogFile(new File(tmp.getRoot(), "log.txt"));
        file.append("a");
        file.append("b");
        assertEquals(Arrays.asList("a", "b"), file.load());
    }

    /** A process killed mid-write leaves a line without '\n'; the next one must not join it. */
    @Test public void appendAfterAPartialLastLineStartsOnANewLine() throws IOException {
        File f = new File(tmp.getRoot(), "log.txt");
        write(f, "a\nhalf");
        EventLogFile file = new EventLogFile(f);
        file.append("c");
        file.append("d");
        assertEquals(Arrays.asList("a", "half", "c", "d"), file.load());
    }

    @Test public void replaceRewritesEverything() throws IOException {
        File f = new File(tmp.getRoot(), "log.txt");
        write(f, "a\nb\n");
        EventLogFile file = new EventLogFile(f);
        assertTrue(file.replace(Arrays.asList("x", "y")));
        file.append("z");
        assertEquals(Arrays.asList("x", "y", "z"), file.load());
    }

    @Test public void replaceThatCannotWriteReportsFailure() {
        EventLogFile file = new EventLogFile(new File(tmp.getRoot(), "missing-dir/log.txt"));
        assertFalse(file.replace(Collections.singletonList("x")));
    }

    @Test public void missingFileLoadsEmpty() {
        assertEquals(Collections.emptyList(), new EventLogFile(new File(tmp.getRoot(), "none")).load());
    }

    private static void write(File f, String text) throws IOException {
        try (OutputStream out = new FileOutputStream(f)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }
}

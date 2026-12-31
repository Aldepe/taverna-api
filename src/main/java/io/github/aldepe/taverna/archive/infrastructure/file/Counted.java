package io.github.aldepe.taverna.archive.infrastructure.file;

import io.github.aldepe.taverna.archive.domain.ArchiveProblem;
import io.github.aldepe.taverna.shared.RefusedException;
import java.io.FilterInputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** So many bytes and no more, whatever a file says about its own size. */
final class Counted {

    private final long most;
    private long bytes;

    private Counted(long most) {
        this.most = most;
    }

    private void count(long some) {
        bytes += some;
        if (bytes > most) {
            throw new RefusedException(ArchiveProblem.FILE_TOO_BIG);
        }
    }

    static InputStream from(InputStream all, long most) {
        var counted = new Counted(most);
        return new FilterInputStream(all) {

            @Override
            public int read() throws IOException {
                var next = super.read();
                counted.count(next < 0 ? 0 : 1);
                return next;
            }

            @Override
            public int read(byte[] into, int offset, int length) throws IOException {
                var some = super.read(into, offset, length);
                counted.count(Math.max(0, some));
                return some;
            }
        };
    }

    static OutputStream to(OutputStream all, long most) {
        var counted = new Counted(most);
        return new FilterOutputStream(all) {

            @Override
            public void write(int one) throws IOException {
                counted.count(1);
                out.write(one);
            }

            @Override
            public void write(byte[] some, int offset, int length) throws IOException {
                counted.count(length);
                out.write(some, offset, length);
            }
        };
    }
}

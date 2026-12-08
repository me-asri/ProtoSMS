package net.mehrzad.protosms.mms.hosting;

import android.util.Log;

import java.io.IOException;
import java.time.Instant;

public interface MmsHostingProvider {
    HostedContent upload(byte[] content) throws IOException;

    abstract class HostedContent {
        public final String url;
        public final Instant expiresAt;

        protected HostedContent(String url, Instant expiresAt) {
            this.url = url;
            this.expiresAt = expiresAt;
        }

        public abstract void delete() throws IOException;

        final void deleteQuietly() {
            try {
                delete();
            } catch (IOException | RuntimeException e) {
                Log.w("MmsHostingProvider", "deleteQuietly: Could not delete hosted MMS content");
            }
        }
    }
}

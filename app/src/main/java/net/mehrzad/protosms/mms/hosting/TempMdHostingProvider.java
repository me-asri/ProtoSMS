package net.mehrzad.protosms.mms.hosting;

import android.net.Uri;
import android.os.CancellationSignal;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.UUID;

public final class TempMdHostingProvider implements MmsHostingProvider {
    private static final String FILENAME = "m";
    private static final String TEMPS_URL = "https://api.temp.md/temps";

    private final CancellationSignal mCancellation;

    public TempMdHostingProvider(CancellationSignal cancellation) {
        mCancellation = cancellation;
    }

    @Override
    public HostedContent upload(byte[] content) throws IOException {
        JSONObject response;
        String tempId;
        String updateToken;
        try {
            response = publish(content);
            tempId = response.getString("tempId");
            updateToken = response.getString("updateToken");
        } catch (JSONException e) {
            throw new IOException("Invalid temp.md response", e);
        }

        try {
            URI site = URI.create(response.getString("canonicalUrl"));
            if (!"https".equalsIgnoreCase(site.getScheme()) || site.getHost() == null) {
                throw new IOException("Invalid hosted URL");
            }
            String location = Uri.parse(site.toASCIIString()).buildUpon()
                    .appendPath(FILENAME).build().toString();
            Instant expiry = Instant.parse(response.getString("expiresAt"));
            return new TempMdContent(location, expiry, tempId, updateToken);
        } catch (IOException | JSONException | IllegalArgumentException | DateTimeParseException e) {
            IOException failure = new IOException("Invalid temp.md response", e);
            try {
                deleteTemp(tempId, updateToken);
            } catch (IOException | RuntimeException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
    }

    private static final class TempMdContent extends HostedContent {
        private final String mTempId;
        private final String mUpdateToken;

        private TempMdContent(String url, Instant expiresAt, String tempId, String updateToken) {
            super(url, expiresAt);
            mTempId = tempId;
            mUpdateToken = updateToken;
        }

        @Override
        public void delete() throws IOException {
            deleteTemp(mTempId, mUpdateToken);
        }
    }

    private static void deleteTemp(String tempId, String updateToken) throws IOException {
        String location = Uri.parse(TEMPS_URL).buildUpon().appendPath(tempId).build().toString();
        HttpURLConnection connection = (HttpURLConnection) new URL(location).openConnection();
        try {
            connection.setRequestMethod("DELETE");
            connection.setConnectTimeout(15_000);
            connection.setReadTimeout(15_000);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Authorization", "Bearer " + updateToken);
            int status = connection.getResponseCode();
            if ((status < 200 || status >= 300) && status != HttpURLConnection.HTTP_NOT_FOUND) {
                throw new IOException("Deletion failed with HTTP " + status);
            }
        } finally {
            connection.disconnect();
        }
    }

    private JSONObject publish(byte[] content) throws IOException, JSONException {
        mCancellation.throwIfCanceled();
        String boundary = UUID.randomUUID().toString();
        HttpURLConnection connection = (HttpURLConnection)
                new URL(TEMPS_URL).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(15_000);
            connection.setReadTimeout(15_000);
            connection.setInstanceFollowRedirects(false);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            mCancellation.throwIfCanceled();
            // Once publishing starts, read the response so a canceled send can revoke the upload.
            try (DataOutputStream output = new DataOutputStream(connection.getOutputStream())) {
                output.writeBytes("--" + boundary + "\r\n"
                        + "Content-Disposition: form-data; name=\"file\"; filename=\"index.html\"\r\n"
                        + "Content-Type: text/html\r\n\r\n"
                        + "\r\n");
                output.writeBytes("--" + boundary + "\r\n"
                        + "Content-Disposition: form-data; name=\"files/" + FILENAME
                        + "\"; filename=\"" + FILENAME + "\"\r\n"
                        + "Content-Type: application/vnd.wap.mms-message\r\n\r\n");
                output.write(content);
                output.writeBytes("\r\n--" + boundary + "--\r\n");
            }
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new IOException("Upload failed with HTTP " + status);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    connection.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder json = new StringBuilder();
                for (String line; (line = reader.readLine()) != null; ) {
                    json.append(line);
                }
                return new JSONObject(json.toString());
            }
        } finally {
            connection.disconnect();
        }
    }
}

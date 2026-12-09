package kr.co.kworks.goodmorning.utils;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class GetFile {
    public static final int HTTP_CONNECTION_TIMEOUT_MS = 3_000;
    private static final int CONTENT_DOWNLOAD_TIMEOUT_MS = 60_000;
    private static final long MAX_CONTENT_LENGTH_BYTES = 200_000_000L;

    public GetFile() {
    }

    // http 프로토콜 화일 다운(text)
    public boolean textDownload(String Url, String FileName, String sSavePath) {
        // 다운 받을 화일이 위치한 서버 경로
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(Url + FileName).openConnection();
            conn.setConnectTimeout(HTTP_CONNECTION_TIMEOUT_MS);
            conn.setReadTimeout(HTTP_CONNECTION_TIMEOUT_MS);
            getCheckedContentLength(conn);
            try (BufferedReader in = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
                 FileOutputStream fos = new FileOutputStream(sSavePath + "/" + FileName)) {
                String inputLine;
                while ((inputLine = in.readLine()) != null) {
                    fos.write((inputLine + "\r\n").getBytes(StandardCharsets.UTF_8));
                }
            }
            Logger.getInstance().info("textDownload complete");
            return true;
        } catch (Exception ex) {
            Logger.getInstance().error("GetFile-TextDownload", ex);
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public boolean contentDownload(String Url, String FileName, String sSavePath, Consumer<Long> callback) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(Url + FileName).openConnection();
            conn.setConnectTimeout(HTTP_CONNECTION_TIMEOUT_MS);
            conn.setReadTimeout(CONTENT_DOWNLOAD_TIMEOUT_MS);
            long fileSize = getCheckedContentLength(conn);
            if (fileSize == 0) throw new IOException("file size zero!");

            try (InputStream input = conn.getInputStream();
                 FileOutputStream output = new FileOutputStream(sSavePath + "/" + FileName)) {
                byte[] buffer = new byte[1024];
                long downloadedFileSize = 0;
                int length;
                while ((length = input.read(buffer)) != -1) {
                    output.write(buffer, 0, length);
                    downloadedFileSize += length;
                    if (callback != null && fileSize > 0) {
                        callback.accept(Math.min(99L, downloadedFileSize * 100L / fileSize));
                    }
                }
            }
            return true;
        } catch (Exception ex) {
            Logger.getInstance().error("GetFile-ContentDownload", ex);
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public boolean contentDownload(String Url, String FileName, String sSavePath) {
        return contentDownload(Url, FileName, sSavePath, null);
    }

    private static long getCheckedContentLength(HttpURLConnection connection) throws IOException {
        long contentLength = connection.getContentLengthLong();
        if (contentLength > MAX_CONTENT_LENGTH_BYTES) {
            throw new IOException("Download Content-Length exceeds 200 MB");
        }
        return contentLength;
    }

    public List<String> readFileToLineList(String filePath) {
        ArrayList<String> lines = new ArrayList<>();
        File file = new File(filePath);
        if (!file.exists()) {
            return lines;
        }

        try (BufferedReader bufferedReader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8), 8 * 1024)) {
            String line;
            while ((line = bufferedReader.readLine()) != null) {
                lines.add(line);
            }
        } catch (Exception e) {
            Logger.getInstance().error("readFile - error", e);
        }

        return lines;
    }
}

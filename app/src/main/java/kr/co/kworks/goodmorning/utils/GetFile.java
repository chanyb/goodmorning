package kr.co.kworks.goodmorning.utils;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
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
        URL Downloadurl;
        boolean isComplete = false;
        try {
            Downloadurl = new URL(Url + FileName);

            // http 프로토콜 연결
            HttpURLConnection conn = (HttpURLConnection) Downloadurl.openConnection();
            conn.setConnectTimeout(HTTP_CONNECTION_TIMEOUT_MS);
            conn.setReadTimeout(HTTP_CONNECTION_TIMEOUT_MS);
            getCheckedContentLength(conn);
            BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
            // 임시 폴더에 다운받음
            FileOutputStream fos = new FileOutputStream(sSavePath + "/" + FileName);

            byte[] contentInBytes;
            String inputLine;
            while ((inputLine = in.readLine()) != null) {
                String data = inputLine + "\r\n";
                contentInBytes = data.getBytes(StandardCharsets.UTF_8);
                fos.write(contentInBytes);
            }
            fos.flush();
            fos.close();
            isComplete = true;
            Logger.getInstance().info("textDownload complete");
        } catch (Exception ex) {
            Logger.getInstance().error("GetFile-TextDownload", ex);
            isComplete = false;
        }
        return isComplete;
    }

    // http 프로토콜 화일 다운(content)
    public boolean contentDownload(String Url, String FileName, String sSavePath, Consumer<Long> callback) {
        // 다운 받을 화일이 위치한 서버 경로
        URL Downloadurl;
        boolean isComplete = false;
        try {
            Downloadurl = new URL(Url + FileName);

            // http 프로토콜 연결
            HttpURLConnection conn = (HttpURLConnection) Downloadurl.openConnection();
            conn.setConnectTimeout(HTTP_CONNECTION_TIMEOUT_MS);
            conn.setReadTimeout(CONTENT_DOWNLOAD_TIMEOUT_MS);

            byte[] buffer = new byte[1024];
            int length = 0;
            long fileSize = getCheckedContentLength(conn);

            if (fileSize == 0) throw new Exception("file size zero!");

            InputStream is = conn.getInputStream();
            // 임시 폴더에 다운받음
            FileOutputStream fos = new FileOutputStream(sSavePath + "/" + FileName, false);

            long downloadedFileSize = 0;
            while ((length = is.read(buffer)) >= 0) {
                downloadedFileSize += length;

                fos.write(buffer, 0, length);

                if (fileSize > 0) {
                    long progress = Math.min(99L, downloadedFileSize * 100L / fileSize);
                    callback.accept(progress);
                }
            }

            fos.flush();
            fos.close();
            is.close();
            isComplete = true;
        } catch (Exception ex) {
            Logger.getInstance().error("GetFile-ContentDownload", ex);
            isComplete = false;
        }
        return isComplete;
    }

    public boolean contentDownload(String Url, String FileName, String sSavePath) {
        // 다운 받을 화일이 위치한 서버 경로
        URL Downloadurl;
        boolean isComplete = false;
        try {
            Downloadurl = new URL(Url + FileName);

            // http 프로토콜 연결
            HttpURLConnection conn = (HttpURLConnection) Downloadurl.openConnection();
            conn.setConnectTimeout(HTTP_CONNECTION_TIMEOUT_MS);
            conn.setReadTimeout(CONTENT_DOWNLOAD_TIMEOUT_MS);

            byte[] buffer = new byte[1024];
            int length = 0;
            long fileSize = getCheckedContentLength(conn);

            if (fileSize == 0) throw new Exception("fileSize zero!");

            InputStream is = conn.getInputStream();
            // 임시 폴더에 다운받음
            FileOutputStream fos = new FileOutputStream(sSavePath + "/" + FileName, false);

            long downloadedFileSize = 0;
            while ((length = is.read(buffer)) >= 0) {
                downloadedFileSize += length;
                long progress = (downloadedFileSize * 100L) / fileSize;
                fos.write(buffer, 0, length);
            }

            fos.flush();
            fos.close();
            is.close();
            isComplete = true;
        } catch (Exception ex) {
            Logger.getInstance().error("GetFile-ContentDownload", ex);
            isComplete = false;
        }
        return isComplete;
    }

    private static long getCheckedContentLength(HttpURLConnection connection) throws IOException {
        long contentLength = connection.getContentLengthLong();
        if (contentLength > MAX_CONTENT_LENGTH_BYTES) {
            connection.disconnect();
            throw new IOException("Download Content-Length exceeds 200 MB");
        }
        return contentLength;
    }

    public List<String> readFileToLineList(String filePath) {
        ArrayList<String> lines = new ArrayList<>();
        Reader reader = null;
        BufferedReader bufferedReader = null;
        File file = new File(filePath);
        if (!file.exists()) {
            return lines;
        }

        try {
            reader = new InputStreamReader(new FileInputStream(filePath), StandardCharsets.UTF_8);
            bufferedReader = new BufferedReader(reader, 8*1024); // 8KB
            String line;
            while ((line = bufferedReader.readLine()) != null) {
                lines.add(line);
            }
        } catch (Exception e) {
            Logger.getInstance().error("readFile - error", e);
        }

        try {
            if (bufferedReader != null) bufferedReader.close();
            if (reader != null) reader.close();
        } catch (IOException e) {
            Logger.getInstance().error("readFile - close error", e);
        }


        return lines;
    }
}

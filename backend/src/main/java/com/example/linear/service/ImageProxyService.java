package com.example.linear.service;

import com.example.linear.common.BusinessException;
import com.example.linear.common.ErrorCode;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class ImageProxyService {

    private static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;
    private static final Set<String> ALLOWED_EXACT_HOSTS = Set.of("nos.netease.com");
    private static final Set<String> ALLOWED_HOST_SUFFIXES = Set.of(".chaoxing.com", ".nosdn.127.net");
    private static final String BROWSER_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
        + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125 Safari/537.36";

    private final HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(8))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build();

    public ProxiedImage fetch(String rawUrl) {
        URI uri = parseAndValidate(rawUrl);
        HttpRequest request = HttpRequest.newBuilder(uri)
            .timeout(Duration.ofSeconds(15))
            .header("User-Agent", BROWSER_USER_AGENT)
            .header("Referer", refererFor(uri))
            .GET()
            .build();
        HttpResponse<byte[]> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "图片读取失败");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.BAD_REQUEST, "图片读取失败");
        }

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "图片读取失败");
        }
        parseAndValidate(response.uri().toString());

        byte[] body = response.body();
        if (body == null || body.length == 0 || body.length > MAX_IMAGE_BYTES) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "图片大小不符合要求");
        }
        String contentType = resolveImageContentType(
            response.headers().firstValue("Content-Type").orElse(""),
            body
        );
        if (contentType == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "图片格式不支持");
        }
        return new ProxiedImage(contentType, body);
    }

    public static URI parseAndValidate(String rawUrl) {
        String cleanedUrl = normalizeQuestionBankImageUrl(stripQuestionBankImageNoise(rawUrl == null ? "" : rawUrl.trim()));
        if (cleanedUrl.isBlank() || cleanedUrl.length() > 3000) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "图片地址不合法");
        }
        URI uri;
        try {
            uri = URI.create(cleanedUrl);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "图片地址不合法");
        }
        if (!isAllowedRemoteImageUri(uri)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "图片地址不在允许范围内");
        }
        return uri;
    }

    public static String stripQuestionBankImageNoise(String rawUrl) {
        if (rawUrl == null) {
            return "";
        }
        int markerIndex = rawUrl.indexOf("#pskt#");
        if (markerIndex >= 0) {
            return rawUrl.substring(0, markerIndex);
        }
        return rawUrl;
    }

    public static String normalizeQuestionBankImageUrl(String rawUrl) {
        if (rawUrl == null) {
            return "";
        }
        return rawUrl.replaceFirst("(?i)^https://p\\.ananas\\.chaoxing\\.com/", "http://p.ananas.chaoxing.com/");
    }

    public static boolean isAllowedRemoteImageUri(URI uri) {
        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (scheme == null || host == null) {
            return false;
        }
        String normalizedScheme = scheme.toLowerCase(Locale.ROOT);
        if (!"http".equals(normalizedScheme) && !"https".equals(normalizedScheme)) {
            return false;
        }
        String normalizedHost = host.toLowerCase(Locale.ROOT);
        if (ALLOWED_EXACT_HOSTS.contains(normalizedHost)) {
            return true;
        }
        return ALLOWED_HOST_SUFFIXES.stream().anyMatch(normalizedHost::endsWith);
    }

    public static String resolveImageContentType(String rawContentType, byte[] body) {
        String normalized = rawContentType == null ? "" : rawContentType.toLowerCase(Locale.ROOT).split(";", 2)[0].trim();
        if ("image/svg+xml".equals(normalized)) {
            return null;
        }
        if (normalized.startsWith("image/")) {
            return normalized;
        }
        if (body.length >= 4 && (body[0] & 0xff) == 0xff && (body[1] & 0xff) == 0xd8 && (body[2] & 0xff) == 0xff) {
            return "image/jpeg";
        }
        if (body.length >= 8
            && (body[0] & 0xff) == 0x89
            && body[1] == 0x50
            && body[2] == 0x4e
            && body[3] == 0x47) {
            return "image/png";
        }
        if (body.length >= 6 && body[0] == 0x47 && body[1] == 0x49 && body[2] == 0x46) {
            return "image/gif";
        }
        if (body.length >= 12
            && body[0] == 0x52
            && body[1] == 0x49
            && body[2] == 0x46
            && body[3] == 0x46
            && body[8] == 0x57
            && body[9] == 0x45
            && body[10] == 0x42
            && body[11] == 0x50) {
            return "image/webp";
        }
        return null;
    }

    private static String refererFor(URI uri) {
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        if (host.endsWith(".chaoxing.com")) {
            return "https://mooc1.chaoxing.com/";
        }
        if (host.endsWith(".nosdn.127.net") || "nos.netease.com".equals(host)) {
            return "https://www.163.com/";
        }
        return uri.getScheme() + "://" + uri.getHost() + "/";
    }

    public record ProxiedImage(String contentType, byte[] body) {
    }
}

package com.mahak.bhidu.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Component
public class ClientIpResolver {

    public static final String MODE_DIRECT = "direct";
    public static final String MODE_RENDER = "render";
    public static final String MODE_VERCEL_RENDER = "vercel-render";

    private static final String PROXY_SECRET_HEADER = "X-Bhidu-Proxy-Secret";
    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$");
    private static final Pattern IPV6_CHARS_PATTERN = Pattern.compile("^[0-9a-fA-F:.]{2,45}$");

    public record ResolvedClientIp(String visitorIp, String edgeIp, boolean verifiedProxy) {
    }

    private final String mode;
    private final String proxySharedSecret;

    @Autowired
    public ClientIpResolver(
            @Value("${bhidu.proxy.mode:direct}") String mode,
            @Value("${bhidu.proxy.shared-secret:}") String proxySharedSecret) {
        this.mode = normalizeMode(mode);
        this.proxySharedSecret = proxySharedSecret == null ? "" : proxySharedSecret.trim();
    }

    public ResolvedClientIp resolve(HttpServletRequest request) {
        String remoteIp = normalizeValidIp(request.getRemoteAddr());
        String fallbackIp = remoteIp != null ? remoteIp : "unknown";

        if (MODE_DIRECT.equals(mode)) {
            return new ResolvedClientIp(fallbackIp, fallbackIp, false);
        }

        String edgeIp = resolveRenderEdgeIp(request, fallbackIp);

        if (MODE_RENDER.equals(mode)) {
            return new ResolvedClientIp(edgeIp, edgeIp, false);
        }

        // MODE_VERCEL_RENDER
        if (!proxySharedSecret.isEmpty()) {
            boolean trusted = constantTimeEquals(proxySharedSecret, request.getHeader(PROXY_SECRET_HEADER));
            if (trusted) {
                String visitorIp = firstNonNull(
                        normalizeValidIp(request.getHeader("X-Vercel-Forwarded-For")),
                        normalizeValidIp(request.getHeader("X-Real-IP")),
                        firstValidFromList(request.getHeader("X-Forwarded-For")),
                        edgeIp);
                return new ResolvedClientIp(visitorIp, edgeIp, true);
            }
            // Secret configured but missing/wrong -> direct hit bypassing Vercel; never trust forwarded visitor headers.
            return new ResolvedClientIp(edgeIp, edgeIp, false);
        }

        // No shared secret configured: use Vercel's visitor header for per-visitor buckets,
        // and keep the unspoofable Render edge IP so InterviewService also caps direct spoofed traffic.
        String visitorIp = firstNonNull(
                normalizeValidIp(request.getHeader("X-Vercel-Forwarded-For")),
                edgeIp);
        return new ResolvedClientIp(visitorIp, edgeIp, false);
    }

    public String getMode() {
        return mode;
    }

    private String resolveRenderEdgeIp(HttpServletRequest request, String fallbackIp) {
        String cfConnecting = normalizeValidIp(request.getHeader("CF-Connecting-IP"));
        if (cfConnecting != null) {
            return cfConnecting;
        }
        String lastForwarded = lastValidFromList(request.getHeader("X-Forwarded-For"));
        return lastForwarded != null ? lastForwarded : fallbackIp;
    }

    private static String firstValidFromList(String header) {
        List<String> valid = parseValidIpList(header);
        return valid.isEmpty() ? null : valid.get(0);
    }

    private static String lastValidFromList(String header) {
        List<String> valid = parseValidIpList(header);
        return valid.isEmpty() ? null : valid.get(valid.size() - 1);
    }

    private static List<String> parseValidIpList(String header) {
        List<String> ips = new ArrayList<>();
        if (header == null || header.isBlank()) {
            return ips;
        }
        for (String part : header.split(",")) {
            String ip = normalizeValidIp(part);
            if (ip != null) {
                ips.add(ip);
            }
        }
        return ips;
    }

    static String normalizeValidIp(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || trimmed.length() > 45) {
            return null;
        }
        var m = IPV4_PATTERN.matcher(trimmed);
        if (m.matches()) {
            for (int i = 1; i <= 4; i++) {
                int octet = Integer.parseInt(m.group(i));
                if (octet < 0 || octet > 255) {
                    return null;
                }
            }
            return trimmed;
        }
        if (trimmed.contains(":") && IPV6_CHARS_PATTERN.matcher(trimmed).matches()) {
            return trimmed.toLowerCase(Locale.ROOT);
        }
        return null;
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        if (actual == null) {
            return false;
        }
        byte[] a = expected.getBytes(StandardCharsets.UTF_8);
        byte[] b = actual.trim().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(a, b);
    }

    private static String normalizeMode(String raw) {
        String value = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        return switch (value) {
            case MODE_RENDER -> MODE_RENDER;
            case MODE_VERCEL_RENDER -> MODE_VERCEL_RENDER;
            default -> MODE_DIRECT;
        };
    }

    private static String firstNonNull(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return "unknown";
    }
}

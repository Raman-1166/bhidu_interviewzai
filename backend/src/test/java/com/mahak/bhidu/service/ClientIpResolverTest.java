package com.mahak.bhidu.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientIpResolverTest {

    @Test
    void directModeIgnoresAllForwardedHeaders() {
        ClientIpResolver resolver = new ClientIpResolver("direct", "");
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("198.51.100.10");
        req.addHeader("X-Forwarded-For", "1.2.3.4");
        req.addHeader("X-Vercel-Forwarded-For", "5.6.7.8");
        req.addHeader("CF-Connecting-IP", "9.9.9.9");

        var resolved = resolver.resolve(req);
        assertEquals("198.51.100.10", resolved.visitorIp());
        assertEquals("198.51.100.10", resolved.edgeIp());
        assertFalse(resolved.verifiedProxy());
    }

    @Test
    void renderModeUsesCfConnectingIpOrRightmostForwardedIp() {
        ClientIpResolver resolver = new ClientIpResolver("render", "");
        MockHttpServletRequest withCf = new MockHttpServletRequest();
        withCf.setRemoteAddr("10.0.0.1");
        withCf.addHeader("X-Forwarded-For", "1.1.1.1, 203.0.113.42");
        withCf.addHeader("CF-Connecting-IP", "203.0.113.42");

        var r1 = resolver.resolve(withCf);
        assertEquals("203.0.113.42", r1.visitorIp());
        assertEquals("203.0.113.42", r1.edgeIp());

        MockHttpServletRequest withoutCf = new MockHttpServletRequest();
        withoutCf.setRemoteAddr("10.0.0.1");
        withoutCf.addHeader("X-Forwarded-For", "1.1.1.1, 203.0.113.55");

        var r2 = resolver.resolve(withoutCf);
        assertEquals("203.0.113.55", r2.visitorIp());
    }

    @Test
    void vercelRenderWithoutSecretTracksVisitorAndUnspoofableEdgeSeparately() {
        ClientIpResolver resolver = new ClientIpResolver("vercel-render", "");
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("10.0.0.1");
        req.addHeader("CF-Connecting-IP", "76.76.21.99");
        req.addHeader("X-Vercel-Forwarded-For", "203.0.113.7");
        req.addHeader("X-Forwarded-For", "203.0.113.7, 76.76.21.99");

        var resolved = resolver.resolve(req);
        assertEquals("203.0.113.7", resolved.visitorIp());
        assertEquals("76.76.21.99", resolved.edgeIp());
        assertFalse(resolved.verifiedProxy());
    }

    @Test
    void vercelRenderWithSecretRejectsSpoofedDirectRequestsAndTrustsVerifiedProxy() {
        ClientIpResolver resolver = new ClientIpResolver("vercel-render", "super-secret-token");

        MockHttpServletRequest spoofed = new MockHttpServletRequest();
        spoofed.setRemoteAddr("10.0.0.1");
        spoofed.addHeader("CF-Connecting-IP", "198.51.100.77");
        spoofed.addHeader("X-Vercel-Forwarded-For", "1.2.3.4");
        spoofed.addHeader("X-Forwarded-For", "1.2.3.4, 198.51.100.77");

        var rSpoofed = resolver.resolve(spoofed);
        assertEquals("198.51.100.77", rSpoofed.visitorIp());
        assertEquals("198.51.100.77", rSpoofed.edgeIp());
        assertFalse(rSpoofed.verifiedProxy());

        MockHttpServletRequest verified = new MockHttpServletRequest();
        verified.setRemoteAddr("10.0.0.1");
        verified.addHeader("CF-Connecting-IP", "76.76.21.99");
        verified.addHeader("X-Vercel-Forwarded-For", "203.0.113.88");
        verified.addHeader("X-Bhidu-Proxy-Secret", "super-secret-token");

        var rVerified = resolver.resolve(verified);
        assertEquals("203.0.113.88", rVerified.visitorIp());
        assertEquals("76.76.21.99", rVerified.edgeIp());
        assertTrue(rVerified.verifiedProxy());
    }

    @Test
    void rejectsMalformedOrNonIpHeaderValues() {
        assertNull(ClientIpResolver.normalizeValidIp("not-an-ip"));
        assertNull(ClientIpResolver.normalizeValidIp("999.1.1.1"));
        assertNull(ClientIpResolver.normalizeValidIp("1.2.3.4;drop table"));
        assertEquals("203.0.113.9", ClientIpResolver.normalizeValidIp(" 203.0.113.9 "));
        assertEquals("2001:db8::1", ClientIpResolver.normalizeValidIp("2001:DB8::1"));
    }
}

package com.platolisto.restaurant_backend.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClientIpResolverTest {

    private static final String TOKEN = "0123456789abcdef0123456789abcdef";

    private static MockHttpServletRequest request(String remoteAddr) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(remoteAddr);
        return request;
    }

    @Test
    void ignoresXForwardedForEvenWhenTrustingProxies() {
        ClientIpResolver resolver = new ClientIpResolver(true, "CF-Connecting-IP", "");
        MockHttpServletRequest request = request("10.0.0.5");
        request.addHeader("X-Forwarded-For", "6.6.6.6, 203.0.113.7");

        assertThat(resolver.resolve(request)).isEqualTo("10.0.0.5");
    }

    @Test
    void usesConfiguredEdgeHeaderWhenTrusted() {
        ClientIpResolver resolver = new ClientIpResolver(true, "CF-Connecting-IP", "");
        MockHttpServletRequest request = request("10.0.0.5");
        request.addHeader("CF-Connecting-IP", "203.0.113.7");

        assertThat(resolver.resolve(request)).isEqualTo("203.0.113.7");
    }

    @Test
    void ignoresEdgeHeaderWhenNotTrusted() {
        ClientIpResolver resolver = new ClientIpResolver(false, "CF-Connecting-IP", "");
        MockHttpServletRequest request = request("10.0.0.5");
        request.addHeader("CF-Connecting-IP", "203.0.113.7");

        assertThat(resolver.resolve(request)).isEqualTo("10.0.0.5");
    }

    @Test
    void rejectsNonIpValuesInEdgeHeader() {
        ClientIpResolver resolver = new ClientIpResolver(true, "CF-Connecting-IP", "");
        MockHttpServletRequest request = request("10.0.0.5");
        request.addHeader("CF-Connecting-IP", "random-key-" + System.nanoTime());

        assertThat(resolver.resolve(request)).isEqualTo("10.0.0.5");
    }

    @Test
    void usesForwardedClientIpFromBffWithValidToken() {
        ClientIpResolver resolver = new ClientIpResolver(true, "CF-Connecting-IP", TOKEN);
        MockHttpServletRequest request = request("10.0.0.5");
        request.addHeader("CF-Connecting-IP", "198.51.100.1"); // IP del servidor de Vercel
        request.addHeader(ClientIpResolver.PROXY_TOKEN_HEADER, TOKEN);
        request.addHeader(ClientIpResolver.FORWARDED_CLIENT_IP_HEADER, "2001:db8::42");

        assertThat(resolver.resolve(request)).isEqualTo("2001:db8::42");
    }

    @Test
    void ignoresForwardedClientIpWithWrongToken() {
        ClientIpResolver resolver = new ClientIpResolver(true, "CF-Connecting-IP", TOKEN);
        MockHttpServletRequest request = request("10.0.0.5");
        request.addHeader("CF-Connecting-IP", "203.0.113.7");
        request.addHeader(ClientIpResolver.PROXY_TOKEN_HEADER, "not-the-token-not-the-token-xxxx");
        request.addHeader(ClientIpResolver.FORWARDED_CLIENT_IP_HEADER, "6.6.6.6");

        assertThat(resolver.resolve(request)).isEqualTo("203.0.113.7");
    }

    @Test
    void ignoresForwardedClientIpWhenTokenNotConfigured() {
        ClientIpResolver resolver = new ClientIpResolver(true, "CF-Connecting-IP", "");
        MockHttpServletRequest request = request("10.0.0.5");
        request.addHeader(ClientIpResolver.PROXY_TOKEN_HEADER, "");
        request.addHeader(ClientIpResolver.FORWARDED_CLIENT_IP_HEADER, "6.6.6.6");

        assertThat(resolver.resolve(request)).isEqualTo("10.0.0.5");
    }

    @Test
    void rejectsShortProxyToken() {
        assertThatThrownBy(() -> new ClientIpResolver(true, "CF-Connecting-IP", "short"))
                .isInstanceOf(IllegalStateException.class);
    }
}

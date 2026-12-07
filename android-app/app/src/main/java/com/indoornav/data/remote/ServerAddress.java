package com.indoornav.data.remote;

import okhttp3.HttpUrl;

/** TLS works on any trusted host; cleartext is for literal local development addresses. */
public final class ServerAddress {
    private ServerAddress() {}

    public static boolean isAllowed(HttpUrl url) {
        if (url == null || !url.username().isEmpty() || !url.password().isEmpty()) return false;
        if (url.isHttps()) return true;
        String host = url.host();
        if (host.equals("localhost") || host.equals("::1")) return true;
        String[] octets = host.split("\\.");
        if (octets.length != 4 || !host.matches("(?:[0-9]{1,3}[.]){3}[0-9]{1,3}")) return false;
        int first = Integer.parseInt(octets[0]);
        int second = Integer.parseInt(octets[1]);
        return first == 127 || first == 10 || (first == 192 && second == 168)
                || (first == 172 && second >= 16 && second <= 31);
    }
}

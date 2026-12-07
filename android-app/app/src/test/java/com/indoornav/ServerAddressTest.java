package com.indoornav;

import com.indoornav.data.remote.ServerAddress;
import okhttp3.HttpUrl;
import org.junit.Test;
import static org.junit.Assert.*;

public class ServerAddressTest {
    @Test public void allowsHttpsAndLocalHttp() {
        assertTrue(ServerAddress.isAllowed(HttpUrl.get("https://example.invalid/")));
        assertTrue(ServerAddress.isAllowed(HttpUrl.get("http://10.0.2.2:8080/")));
        assertTrue(ServerAddress.isAllowed(HttpUrl.get("http://192.168.1.105:8080/")));
        assertTrue(ServerAddress.isAllowed(HttpUrl.get("http://172.31.1.10:8080/")));
    }

    @Test public void rejectsRemoteHttpAndEmbeddedCredentials() {
        assertFalse(ServerAddress.isAllowed(HttpUrl.get("http://172.32.1.10:8080/")));
        assertFalse(ServerAddress.isAllowed(HttpUrl.get("http://example.invalid/")));
        assertFalse(ServerAddress.isAllowed(HttpUrl.get("https://admin:example@example.invalid/")));
    }
}

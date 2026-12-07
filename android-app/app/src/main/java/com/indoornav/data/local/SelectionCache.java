package com.indoornav.data.local;

import android.content.SharedPreferences;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.lang.reflect.Type;
import java.util.Collections;
import java.util.List;

/** Last successful configuration reads, isolated by backend and mode. */
public final class SelectionCache {
    private final SharedPreferences preferences;
    private final String scope;
    private final Gson gson = new Gson();

    public SelectionCache(SharedPreferences preferences, String server, boolean demo) {
        this.preferences = preferences;
        this.scope = "configuration:" + server + ":" + demo + ":";
    }

    public void write(String kind, List<?> values) {
        preferences.edit().putString(scope + kind, gson.toJson(values)).apply();
    }

    public <T> List<T> read(String kind, Type type) {
        try {
            List<T> records = gson.fromJson(preferences.getString(scope + kind, "[]"), type);
            return records == null ? Collections.emptyList() : records;
        } catch (JsonParseException error) {
            return Collections.emptyList();
        }
    }
}

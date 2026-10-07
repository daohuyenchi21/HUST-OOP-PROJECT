package com.smartexam.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public final class JsonUtil {
    public static final Gson GSON = new GsonBuilder().serializeNulls().create();
    private JsonUtil() {}
    public static JsonObject object(String json){return JsonParser.parseString(json).getAsJsonObject();}
}

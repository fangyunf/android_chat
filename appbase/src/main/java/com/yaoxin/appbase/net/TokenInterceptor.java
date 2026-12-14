package com.yaoxin.appbase.net;

import androidx.annotation.NonNull;


import com.google.gson.Gson;
import com.yaoxin.appbase.model.UserBean;
import com.yaoxin.appbase.utils.AESUtil;
import com.yaoxin.appbase.utils.DataUtil;
import com.yaoxin.appbase.utils.YunxinIdAesKey;

import java.io.IOException;
import java.util.HashMap;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Author will·
 * Created at 2018/11/13.
 * okhttp拦截器,统一在请求头添加token
 */

public class TokenInterceptor implements Interceptor {
    @Override
    public Response intercept(@NonNull Chain chain) throws IOException {
        Request original = chain.request();
        RequestBody originalBody = original.body();
        // 切换账号期间本地凭证可能处于重置状态，这里做空安全，避免后台线程空指针
        String token = DataUtil.getToken();
        UserBean user = DataUtil.getUserInfo();
        String phone = user == null ? null : user.phoneNo;
        boolean hasAuth = token != null && !token.isEmpty() && phone != null && !phone.isEmpty();
//        if (originalBody.contentType().subtype().equals("form-data")) {
//            return chain.proceed(original);
//        }
        if (originalBody != null && originalBody.contentType() != null && !originalBody.contentType().subtype().equals("form-data")) {
            // 将请求体转换为字符串
            okio.Buffer buffer = new okio.Buffer();
            originalBody.writeTo(buffer);
            String oldBody = buffer.readUtf8();

            // /customer/yunxinId 使用专用 AES key
            String customAesKey = original.url().encodedPath().endsWith("/customer/yunxinId")
                    ? YunxinIdAesKey.aesKey()
                    : null;
            String newBody = modifyRequestBody(oldBody, customAesKey);

            // 创建新的请求体
            RequestBody newRequestBody = RequestBody.create(newBody, originalBody.contentType());

            Request.Builder builder = original.newBuilder();
            if (hasAuth) {
                builder.addHeader("Authorization", token);
                builder.addHeader("phone", phone);
            }
            // 创建新的请求
            Request newRequest = builder
                    .method(original.method(), newRequestBody)
                    .build();

            return chain.proceed(newRequest);
        }
        //请求定制：添加请求头
        Request.Builder requestBuilder = original.newBuilder();
        if (hasAuth) {
            requestBuilder.addHeader("Authorization", token);
            requestBuilder.addHeader("phone", phone);
        }
        original = requestBuilder.build();
        return chain.proceed(original);
    }
    private String modifyRequestBody(String oldBody, String customAesKey) {
        String s;
        try {
            s = customAesKey != null
                    ? AESUtil.aesEncrypt(oldBody, customAesKey)
                    : AESUtil.aesEncrypt(oldBody);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        HashMap<String, String> map = new HashMap<>();
        map.put("param", s);
        return new Gson().toJson(map);
    }

}

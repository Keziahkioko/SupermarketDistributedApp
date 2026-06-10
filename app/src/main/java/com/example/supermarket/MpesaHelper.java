package com.example.supermarket;

import android.util.Base64;
import android.util.Log;
import androidx.annotation.NonNull;
import com.google.gson.annotations.SerializedName;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;

public class MpesaHelper {


    private static final String CONSUMER_KEY = "ryIQT6fz38xNyAGlVLqwXoFlEabFm2S4AhwG36FqWI4jQeMj";
    private static final String CONSUMER_SECRET = "oKNo0L08aznAX4zJt8icEgnX2iX2lDOnJI7sRqqzLGqPl9VSEiaNZsY7veY5d78E";
    // ================================================================

    private static final String BUSINESS_SHORT_CODE = "174379";
    private static final String PASSKEY = "bfb279f9aa9bdbcf158e97dd71a467cd2e0c893059b10f78e6b72ada1ed2c919";
    private static final String BASE_URL = "https://sandbox.safaricom.co.ke/";

    // Interface defining the API calls
    public interface DarajaApi {
        @GET("oauth/v1/generate?grant_type=client_credentials")
        Call<AccessTokenResponse> getAccessToken(@Header("Authorization") String authHeader);

        @POST("mpesa/stkpush/v1/processrequest")
        Call<STKPushResponse> sendSTKPush(@Header("Authorization") String token, @Body STKPushRequest request);
    }

    // --- LOGIC TO TRIGGER PAYMENT ---
    public static void pay(String phoneNumber, int amount, PaymentListener listener) {
        // 1. Setup Retrofit
        HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
        logging.setLevel(HttpLoggingInterceptor.Level.BODY);
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(logging).build();

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .client(client)
                .build();

        DarajaApi api = retrofit.create(DarajaApi.class);

        // 2. Authenticate (Get Token)
        String keys = CONSUMER_KEY + ":" + CONSUMER_SECRET;
        String authHeader = "Basic " + Base64.encodeToString(keys.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);

        api.getAccessToken(authHeader).enqueue(new Callback<AccessTokenResponse>() {
            @Override
            public void onResponse(@NonNull Call<AccessTokenResponse> call, @NonNull retrofit2.Response<AccessTokenResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    String token = "Bearer " + response.body().access_token;
                    performSTKPush(api, token, phoneNumber, amount, listener);
                } else {
                    listener.onError("Auth Failed: Check Keys");
                }
            }
            @Override
            public void onFailure(@NonNull Call<AccessTokenResponse> call, @NonNull Throwable t) {
                listener.onError("Network Error: " + t.getMessage());
            }
        });
    }

    private static void performSTKPush(DarajaApi api, String token, String phone, int amount, PaymentListener listener) {
        String timestamp = new SimpleDateFormat("yyyyMMddHHmmss", Locale.getDefault()).format(new Date());
        String password = Base64.encodeToString((BUSINESS_SHORT_CODE + PASSKEY + timestamp).getBytes(), Base64.NO_WRAP);

        // Format phone number (Must be 254...)
        if (phone.startsWith("0")) phone = "254" + phone.substring(1);
        if (phone.startsWith("+")) phone = phone.substring(1);

        STKPushRequest request = new STKPushRequest(
                BUSINESS_SHORT_CODE, password, timestamp, "CustomerPayBillOnline",
                amount, phone, BUSINESS_SHORT_CODE, phone,
                "https://mydomain.com/callback", // Callback URL (Dummy)
                "Supermarket", "Drink Payment"
        );

        api.sendSTKPush(token, request).enqueue(new Callback<STKPushResponse>() {
            @Override
            public void onResponse(@NonNull Call<STKPushResponse> call, @NonNull retrofit2.Response<STKPushResponse> response) {
                if (response.isSuccessful()) {
                    listener.onSuccess();
                } else {
                    listener.onError("STK Failed");
                }
            }
            @Override
            public void onFailure(@NonNull Call<STKPushResponse> call, @NonNull Throwable t) {
                listener.onError(t.getMessage());
            }
        });
    }

    // --- HELPER CLASSES (Models) ---
    public interface PaymentListener {
        void onSuccess();
        void onError(String error);
    }

    private static class AccessTokenResponse {
        @SerializedName("access_token") String access_token;
    }

    private static class STKPushResponse {
        @SerializedName("ResponseCode") String ResponseCode;
        @SerializedName("ResponseDescription") String ResponseDescription;
    }

    private static class STKPushRequest {
        String BusinessShortCode, Password, Timestamp, TransactionType, Amount, PartyA, PartyB, PhoneNumber, CallBackURL, AccountReference, TransactionDesc;

        public STKPushRequest(String businessShortCode, String password, String timestamp, String transactionType, int amount, String partyA, String partyB, String phoneNumber, String callBackURL, String accountReference, String transactionDesc) {
            BusinessShortCode = businessShortCode; Password = password; Timestamp = timestamp; TransactionType = transactionType; Amount = String.valueOf(amount); PartyA = partyA; PartyB = partyB; PhoneNumber = phoneNumber; CallBackURL = callBackURL; AccountReference = accountReference; TransactionDesc = transactionDesc;
        }
    }
}
package com.example.azotamini.core.auth;

import static org.junit.Assert.*;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.example.azotamini.core.R;
import com.example.azotamini.core.auth.ForgotPasswordViewModel.State;
import com.example.azotamini.core.auth.ForgotPasswordViewModel.Step;
import com.example.azotamini.core.network.SupabaseAuthApi;
import com.google.gson.JsonParser;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.io.IOException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class ForgotPasswordViewModelTest {
    private static final String EMAIL = "test@example.com";
    private static final String TOKEN = "{\"access_token\":\"temporary\"}";

    @Rule public InstantTaskExecutorRule executor = new InstantTaskExecutorRule();

    private final ForgotPasswordViewModel model = new ForgotPasswordViewModel();
    private final BlockingQueue<State> results = new LinkedBlockingQueue<>();
    private final BlockingQueue<Request> requests = new LinkedBlockingQueue<>();
    private SupabaseAuthApi api;
    private volatile int status = 200;
    private volatile String json = "{}";

    @Before
    public void setUp() {
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
            requests.add(chain.request());
            if (status == 0) throw new IOException("offline");
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(status).message("test")
                    .body(ResponseBody.create(json, MediaType.get("application/json"))).build();
        }).build();
        api = new Retrofit.Builder().baseUrl("https://example.invalid/").client(client)
                .callbackExecutor(Runnable::run).addConverterFactory(GsonConverterFactory.create())
                .build().create(SupabaseAuthApi.class);
        model.state().observeForever(state -> {
            if (!state.loading()) results.add(state);
        });
        results.clear();
    }

    private void expect(Step step, int error) throws InterruptedException {
        State state = results.poll(5, TimeUnit.SECONDS);
        assertNotNull(state);
        assertEquals(step, state.step());
        assertEquals(error, state.error());
    }

    private void request(String method, String path, String body, String authorization) throws IOException {
        Request request = requests.remove();
        assertEquals(method, request.method());
        assertEquals("/auth/v1/" + path, request.url().encodedPath());
        assertEquals(authorization, request.header("Authorization"));
        Buffer buffer = new Buffer();
        request.body().writeTo(buffer);
        assertEquals(JsonParser.parseString(body), JsonParser.parseString(buffer.readUtf8()));
    }

    private void send() throws Exception {
        model.sendCode(api, " " + EMAIL + " ");
        expect(Step.CODE, 0);
        request("POST", "recover", "{\"email\":\"test@example.com\"}", null);
    }

    private void verify() throws Exception {
        send();
        json = TOKEN;
        model.verifyCode(api, "012345");
        expect(Step.PASSWORD, 0);
        request("POST", "verify",
                "{\"type\":\"recovery\",\"email\":\"test@example.com\",\"token\":\"012345\"}", null);
    }

    @Test
    public void onlyVerifiedRecoveryCanChangePassword() throws Exception {
        model.updatePassword(api, "newPass1", "newPass1");
        assertTrue(requests.isEmpty());
        verify();
        model.updatePassword(api, "short", "short");
        expect(Step.PASSWORD, R.string.core_recovery_invalid_password);
        model.updatePassword(api, "newPass1", "different");
        expect(Step.PASSWORD, R.string.core_recovery_mismatch);
        assertTrue(requests.isEmpty());
        model.updatePassword(api, "newPass1", "newPass1");
        expect(Step.DONE, 0);
        request("PUT", "user", "{\"password\":\"newPass1\"}", "Bearer temporary");
        model.updatePassword(api, "another", "another");
        assertTrue(requests.isEmpty());
    }

    @Test
    public void invalidCodeAndMissingTokenStayOnVerification() throws Exception {
        send();
        status = 403;
        model.verifyCode(api, "123456");
        expect(Step.CODE, R.string.core_recovery_expired);
        status = 200;
        model.verifyCode(api, "123456");
        expect(Step.CODE, R.string.core_recovery_error);
        model.changeEmail();
        expect(Step.EMAIL, 0);
    }

    @Test
    public void resendKeepsOriginalAddressAndRecoversFromRateLimit() throws Exception {
        send();
        status = 429;
        model.sendCode(api, "other@example.com");
        expect(Step.CODE, R.string.core_recovery_rate_limit);
        request("POST", "recover", "{\"email\":\"test@example.com\"}", null);
        status = 200;
        model.sendCode(api, EMAIL);
        expect(Step.CODE, 0);
        assertTrue(model.state().getValue().resent());
    }

    @Test
    public void expiredSessionRequiresAnotherCode() throws Exception {
        verify();
        status = 401;
        model.updatePassword(api, "newPass1", "newPass1");
        expect(Step.EMAIL, R.string.core_recovery_session_expired);
        requests.clear();
        model.updatePassword(api, "newPass1", "newPass1");
        assertTrue(requests.isEmpty());
    }

    @Test
    public void canRetryAfterConnectionFailureAndRejectedPassword() throws Exception {
        status = 0;
        model.sendCode(api, EMAIL);
        expect(Step.EMAIL, R.string.core_recovery_network);
        requests.clear();
        status = 200;
        verify();
        status = 422;
        model.updatePassword(api, "newPass1", "newPass1");
        expect(Step.PASSWORD, R.string.core_recovery_rejected);
        status = 200;
        model.updatePassword(api, "newPass2", "newPass2");
        expect(Step.DONE, 0);
    }
}

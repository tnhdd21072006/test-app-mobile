package com.example.azotamini.core.auth;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.azotamini.core.R;
import com.example.azotamini.core.model.auth.AuthResponse;
import com.example.azotamini.core.network.SupabaseAuthApi;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ForgotPasswordViewModel extends ViewModel {
    enum Step { EMAIL, CODE, PASSWORD, DONE }

    record State(Step step, String email, boolean loading, int error, boolean resent) {}

    private final MutableLiveData<State> state =
            new MutableLiveData<>(new State(Step.EMAIL, "", false, 0, false));
    private Call<?> pending;
    // Only keep this credential in memory for the lifetime of this recovery flow.
    private String recoveryToken;

    LiveData<State> state() {
        return state;
    }

    void changeEmail() {
        State current = state.getValue();
        if (pending == null && current.step() == Step.CODE) {
            state.setValue(new State(Step.EMAIL, current.email(), false, 0, false));
        }
    }

    void sendCode(SupabaseAuthApi api, String email) {
        Step step = state.getValue().step();
        if (pending != null || (step != Step.EMAIL && step != Step.CODE)) return;
        if (step == Step.CODE) email = state.getValue().email();
        String address = email.trim();
        submit(api.requestRecovery(Collections.singletonMap("email", address)), Step.EMAIL, address, ignored ->
                state.setValue(new State(Step.CODE, address, false, 0, step == Step.CODE)));
    }

    void verifyCode(SupabaseAuthApi api, String code) {
        State current = state.getValue();
        if (pending != null || current.step() != Step.CODE) return;
        Map<String, String> body = new HashMap<>();
        body.put("type", "recovery");
        body.put("email", current.email());
        body.put("token", code);
        submit(api.verifyRecovery(body), Step.CODE, current.email(), response -> {
            if (response == null || response.accessToken == null || response.accessToken.trim().isEmpty()) {
                fail(R.string.core_recovery_error);
                return;
            }
            recoveryToken = response.accessToken;
            state.setValue(new State(Step.PASSWORD, current.email(), false, 0, false));
        });
    }

    void updatePassword(SupabaseAuthApi api, String password, String confirmation) {
        State current = state.getValue();
        if (pending != null || current.step() != Step.PASSWORD || recoveryToken == null) return;
        if (password.length() < 6 || !password.equals(password.trim())) {
            fail(R.string.core_recovery_invalid_password);
            return;
        }
        if (!password.equals(confirmation)) {
            fail(R.string.core_recovery_mismatch);
            return;
        }
        submit(api.updatePassword("Bearer " + recoveryToken, Collections.singletonMap("password", password)),
                Step.PASSWORD, current.email(), ignored -> {
                    recoveryToken = null;
                    state.setValue(new State(Step.DONE, current.email(), false, 0, false));
                });
    }

    private <T> void submit(Call<T> request, Step operation, String email, Consumer<T> success) {
        pending = request;
        state.setValue(new State(state.getValue().step(), email, true, 0, false));
        request.enqueue(new Callback<T>() {
            @Override
            public void onResponse(Call<T> call, Response<T> response) {
                if (pending != call) return;
                pending = null;
                if (response.isSuccessful()) {
                    success.accept(response.body());
                } else {
                    if (response.errorBody() != null) response.errorBody().close();
                    handleError(operation, response.code());
                }
            }

            @Override
            public void onFailure(Call<T> call, Throwable t) {
                if (pending != call) return;
                pending = null;
                fail(R.string.core_recovery_network);
            }
        });
    }

    private void handleError(Step step, int status) {
        if (status == 429) {
            fail(R.string.core_recovery_rate_limit);
        } else if (step == Step.PASSWORD && (status == 401 || status == 403)) {
            recoveryToken = null;
            state.setValue(new State(Step.EMAIL, state.getValue().email(), false,
                    R.string.core_recovery_session_expired, false));
        } else if (step == Step.PASSWORD && (status == 400 || status == 422)) {
            fail(R.string.core_recovery_rejected);
        } else if (step == Step.CODE
                && (status == 400 || status == 403 || status == 422)) {
            fail(R.string.core_recovery_expired);
        } else {
            fail(R.string.core_recovery_error);
        }
    }

    private void fail(int message) {
        State current = state.getValue();
        state.setValue(new State(current.step(), current.email(), false, message, false));
    }

    @Override
    protected void onCleared() {
        recoveryToken = null;
        if (pending != null) {
            pending.cancel();
            pending = null;
        }
    }
}

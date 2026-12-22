package com.example.azotamini.core.auth;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.example.azotamini.core.R;
import com.example.azotamini.core.auth.ForgotPasswordViewModel.State;
import com.example.azotamini.core.auth.ForgotPasswordViewModel.Step;
import com.example.azotamini.core.databinding.CoreActivityForgotPasswordBinding;
import com.example.azotamini.core.network.RetrofitClient;
import com.example.azotamini.core.network.SupabaseAuthApi;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;

public class ForgotPasswordActivity extends AppCompatActivity {
    static final String EXTRA_EMAIL = "recovery_email";

    private CoreActivityForgotPasswordBinding binding;
    private ForgotPasswordViewModel model;
    private SupabaseAuthApi api;
    private Step displayedStep;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = CoreActivityForgotPasswordBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyInsets(this, binding.getRoot());

        api = RetrofitClient.getInstance(this).getAuthApi();
        model = new ViewModelProvider(this).get(ForgotPasswordViewModel.class);
        binding.etEmail.setText(savedInstanceState == null
                ? getIntent().getStringExtra(EXTRA_EMAIL) : savedInstanceState.getString(EXTRA_EMAIL));
        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnChangeEmail.setOnClickListener(v -> model.changeEmail());
        binding.btnResend.setOnClickListener(v -> model.sendCode(api, model.state().getValue().email()));
        binding.btnSubmit.setOnClickListener(v -> submit());
        model.state().observe(this, this::render);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(EXTRA_EMAIL, binding.etEmail.getText().toString());
    }

    private void submit() {
        binding.tvError.setVisibility(View.GONE);
        switch (displayedStep) {
            case EMAIL -> {
                String email = binding.etEmail.getText().toString().trim();
                if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    showError(R.string.core_recovery_invalid_email);
                    return;
                }
                model.sendCode(api, email);
            }
            case CODE -> {
                String code = binding.etCode.getText().toString().trim();
                if (!code.matches("[0-9]{6,10}")) {
                    showError(R.string.core_recovery_invalid_code);
                    return;
                }
                model.verifyCode(api, code);
            }
            case PASSWORD -> model.updatePassword(api, binding.etPassword.getText().toString(),
                    binding.etConfirm.getText().toString());
            case DONE -> finish();
        }
    }

    private void render(State state) {
        Step step = state.step();
        if (step == Step.DONE) {
            setResult(RESULT_OK, new Intent().putExtra(EXTRA_EMAIL, state.email()));
            Toast.makeText(this, R.string.core_recovery_success, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        boolean email = step == Step.EMAIL;
        boolean code = step == Step.CODE;
        boolean password = step == Step.PASSWORD;
        if (step != displayedStep || state.resent()) {
            binding.etCode.setText("");
            binding.etPassword.setText("");
            binding.etConfirm.setText("");
            if (!state.email().isEmpty()) binding.etEmail.setText(state.email());
            displayedStep = step;
        }
        binding.tvTitle.setText(email ? R.string.core_recovery_title :
                code ? R.string.core_recovery_code_title : R.string.core_recovery_reset);
        binding.tvDescription.setText(code ? getString(R.string.core_recovery_sent, state.email()) :
                getString(email ? R.string.core_recovery_intro : R.string.core_recovery_password_hint));
        binding.btnSubmit.setText(email ? R.string.core_recovery_send :
                code ? R.string.core_recovery_verify : R.string.core_recovery_save);
        binding.tilEmail.setVisibility(email ? View.VISIBLE : View.GONE);
        binding.tilCode.setVisibility(code ? View.VISIBLE : View.GONE);
        binding.tilPassword.setVisibility(password ? View.VISIBLE : View.GONE);
        binding.tilConfirm.setVisibility(password ? View.VISIBLE : View.GONE);
        binding.btnResend.setVisibility(code ? View.VISIBLE : View.GONE);
        binding.btnChangeEmail.setVisibility(code ? View.VISIBLE : View.GONE);
        binding.pbLoading.setVisibility(state.loading() ? View.VISIBLE : View.GONE);
        for (View view : new View[]{binding.btnSubmit, binding.btnResend, binding.btnChangeEmail,
                binding.tilEmail, binding.tilCode, binding.tilPassword, binding.tilConfirm}) {
            view.setEnabled(!state.loading());
        }
        binding.tvError.setVisibility(View.GONE);
        if (state.error() != 0) showError(state.error());
        if (state.resent()) Toast.makeText(this, R.string.core_recovery_resent, Toast.LENGTH_SHORT).show();
    }

    private void showError(int message) {
        binding.tvError.setText(message);
        binding.tvError.setVisibility(View.VISIBLE);
    }
}

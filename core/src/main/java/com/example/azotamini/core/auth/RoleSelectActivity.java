package com.example.azotamini.core.auth;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.azotamini.core.databinding.CoreActivityRoleSelectBinding;
import com.example.azotamini.core.session.SessionManager;
import com.example.azotamini.core.ui.EdgeToEdgeHelper;

public class RoleSelectActivity extends AppCompatActivity {
    private CoreActivityRoleSelectBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.activity.EdgeToEdge.enable(this);
        binding = CoreActivityRoleSelectBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyInsets(this, binding.getRoot());

        SessionManager sessionManager = new SessionManager(this);
        if (sessionManager.isLoggedIn()) {
            if (sessionManager.isTeacher()) {
                try {
                    startActivity(new Intent(this, Class.forName("com.example.azotamini.teacher.teacher.TeacherDashboardActivity")));
                } catch (ClassNotFoundException e) {
                    e.printStackTrace();
                }
            } else {
                try {
                    startActivity(new Intent(this, Class.forName("com.example.azotamini.student.StudentHomeActivity")));
                } catch (ClassNotFoundException e) {
                    e.printStackTrace();
                }
            }
            finish();
            return;
        }

        binding.cvRoleTeacher.setOnClickListener(v -> {
            Intent intent = new Intent(this, LoginActivity.class);
            intent.putExtra("EXTRA_SELECTED_ROLE", "TEACHER");
            startActivity(intent);
        });

        binding.cvRoleStudent.setOnClickListener(v -> {
            Intent intent = new Intent(this, LoginActivity.class);
            intent.putExtra("EXTRA_SELECTED_ROLE", "STUDENT");
            startActivity(intent);
        });
    }
}

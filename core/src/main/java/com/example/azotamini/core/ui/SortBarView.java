package com.example.azotamini.core.ui;

import android.content.Context;
import android.graphics.Color;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.example.azotamini.core.R;
import com.example.azotamini.core.utils.ListSortHelper.SortDirection;
import com.example.azotamini.core.utils.ListSortHelper.SortField;
import com.google.android.material.button.MaterialButton;

public class SortBarView extends LinearLayout {

    public interface OnSortChangeListener {
        void onSortChanged(SortField field, SortDirection direction);
    }

    private TextView tvLabel;
    private MaterialButton btnTime;
    private MaterialButton btnScore;
    private MaterialButton btnDirection;

    private SortField currentField = SortField.TIME;
    private SortDirection currentDirection = SortDirection.DESC;
    private boolean showScoreOption = true;

    private OnSortChangeListener listener;

    public SortBarView(Context context) {
        super(context);
        init(context);
    }

    public SortBarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public SortBarView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setOrientation(HORIZONTAL);
        LayoutInflater.from(context).inflate(R.layout.core_view_sort_bar, this, true);

        tvLabel = findViewById(R.id.tvSortLabel);
        btnTime = findViewById(R.id.btnSortTime);
        btnScore = findViewById(R.id.btnSortScore);
        btnDirection = findViewById(R.id.btnSortDirection);

        btnTime.setOnClickListener(v -> {
            if (currentField == SortField.TIME) {
                toggleDirection();
            } else {
                currentField = SortField.TIME;
                currentDirection = SortDirection.DESC;
                updateUIAndNotify();
            }
        });

        btnScore.setOnClickListener(v -> {
            if (currentField == SortField.SCORE) {
                toggleDirection();
            } else {
                currentField = SortField.SCORE;
                currentDirection = SortDirection.DESC;
                updateUIAndNotify();
            }
        });

        btnDirection.setOnClickListener(v -> toggleDirection());

        updateUI();
    }

    private void toggleDirection() {
        currentDirection = (currentDirection == SortDirection.DESC) ? SortDirection.ASC : SortDirection.DESC;
        updateUIAndNotify();
    }

    private void updateUIAndNotify() {
        updateUI();
        if (listener != null) {
            listener.onSortChanged(currentField, currentDirection);
        }
    }

    public void setShowScoreOption(boolean show) {
        this.showScoreOption = show;
        if (!show) {
            currentField = SortField.TIME;
        }
        updateUI();
    }

    public void setOnSortChangeListener(OnSortChangeListener listener) {
        this.listener = listener;
    }

    public SortField getCurrentField() {
        return currentField;
    }

    public SortDirection getCurrentDirection() {
        return currentDirection;
    }

    public void updateUI() {
        if (!showScoreOption) {
            btnTime.setVisibility(GONE);
            btnScore.setVisibility(GONE);
            if (currentDirection == SortDirection.DESC) {
                btnDirection.setText("↓ Mới nhất → Cũ nhất");
            } else {
                btnDirection.setText("↑ Cũ nhất → Mới nhất");
            }
        } else {
            btnTime.setVisibility(VISIBLE);
            btnScore.setVisibility(VISIBLE);

            if (currentField == SortField.TIME) {
                applyActiveStyle(btnTime);
                applyInactiveStyle(btnScore);
                if (currentDirection == SortDirection.DESC) {
                    btnDirection.setText("↓ Mới → Cũ");
                } else {
                    btnDirection.setText("↑ Cũ → Mới");
                }
            } else {
                applyActiveStyle(btnScore);
                applyInactiveStyle(btnTime);
                if (currentDirection == SortDirection.DESC) {
                    btnDirection.setText("↓ Cao → Thấp");
                } else {
                    btnDirection.setText("↑ Thấp → Cao");
                }
            }
        }
    }

    private void applyActiveStyle(MaterialButton btn) {
        btn.setBackgroundColor(Color.parseColor("#E3F2FD"));
        btn.setTextColor(Color.parseColor("#1565C0"));
        btn.setStrokeColor(android.content.res.ColorStateList.valueOf(Color.parseColor("#1565C0")));
    }

    private void applyInactiveStyle(MaterialButton btn) {
        btn.setBackgroundColor(Color.parseColor("#F8FAFC"));
        btn.setTextColor(Color.parseColor("#334155"));
        btn.setStrokeColor(android.content.res.ColorStateList.valueOf(Color.parseColor("#CBD5E1")));
    }
}

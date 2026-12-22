package com.example.azotamini.core.session;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

/** Private, account-scoped drafts. The value contains IDs and progress, never the exam key. */
public final class ExamDraftStore {
    private static final String LAST = "last";
    private final SharedPreferences prefs;
    private final String student;

    public ExamDraftStore(Context context, String studentId) {
        student = studentId;
        prefs = context.getApplicationContext().getSharedPreferences("exam_drafts", Context.MODE_PRIVATE);
    }

    private String key(String roomId, String examId, String code) {
        return Uri.encode(student) + "/" + Uri.encode(roomId) + "/" + Uri.encode(examId) + "/" + Uri.encode(code);
    }

    public String read(String roomId, String examId, String code) {
        return prefs.getString(key(roomId, examId, code), null);
    }

    public void save(String roomId, String examId, String code, String json) {
        if (student == null || student.isEmpty() || roomId == null || roomId.isEmpty()
                || examId == null || code == null || code.isEmpty()) return;
        String id = key(roomId, examId, code);
        prefs.edit().putString(id, json).putString(LAST + student, id).apply();
    }

    public String lastRoomCode() {
        String id = prefs.getString(LAST + student, null);
        if (id == null || !prefs.contains(id)) return null;
        return Uri.decode(id.substring(id.lastIndexOf('/') + 1));
    }

    public void clear(String roomId, String examId, String code) {
        String id = key(roomId, examId, code);
        SharedPreferences.Editor edit = prefs.edit().remove(id);
        if (id.equals(prefs.getString(LAST + student, null))) edit.remove(LAST + student);
        edit.apply();
    }

    public void forgetClosedRoom(String code) {
        if (code.equals(lastRoomCode())) {
            String id = prefs.getString(LAST + student, null);
            prefs.edit().remove(id).remove(LAST + student).apply();
        }
    }
}

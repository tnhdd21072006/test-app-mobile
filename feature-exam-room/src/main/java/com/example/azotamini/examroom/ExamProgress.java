package com.example.azotamini.examroom;

import com.example.azotamini.core.model.Option;
import com.example.azotamini.core.model.Question;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Lớp quản lý trạng thái và tiến độ bài làm thi của sinh viên.
 * Lưu giữ đáp án đã chọn, danh sách đặt cờ phân vân, thứ tự xáo trộn câu hỏi/đáp án,
 * số lần vi phạm chuyển tab và đồng bộ thời gian tính giờ làm bài từ server.
 */
final class ExamProgress {
    /** Map lưu trữ các lựa chọn đáp án (Question ID -> Option ID) */
    final Map<String, String> selections = new HashMap<>();
    /** Tập hợp các ID câu hỏi được gắn cờ phân vân */
    final Set<String> flags = new HashSet<>();
    /** Danh sách lưu thứ tự câu hỏi (sau khi xáo trộn nếu có) */
    private final List<String> questionOrder = new ArrayList<>();
    /** Map lưu thứ tự các lựa chọn đáp án của từng câu hỏi */
    private final Map<String, List<String>> optionOrder = new HashMap<>();
    /** Chỉ số câu hỏi hiện tại sinh viên đang làm */
    int index;
    /** Số lần thoát/chuyển tab vi phạm gian lận */
    int violations;
    /** Mốc thời gian đếm ngược kết thúc bài thi (Epoch/Elapsed millis) */
    long deadlineMillis;
    private long wallDeadlineMillis;
    private int boot = -1;
    /** Thời điểm bắt đầu thi (ISO String UTC) */
    String startedAt;
    /** Thời điểm nộp bài */
    String submittedAt;
    /** ID bản ghi nộp bài (Submission ID) */
    String submissionId;
    /** Đánh dấu xem đã thử tạo draft/submission chưa */
    boolean creationAttempted;

    /**
     * Chuẩn bị và đồng bộ danh sách câu hỏi/đáp án theo cấu hình xáo trộn.
     *
     * @param questions        Danh sách câu hỏi
     * @param shuffleQuestions Cấu hình xáo câu hỏi
     * @param shuffleOptions   Cấu hình xáo đáp án
     * @return true nếu dữ liệu hợp lệ và khởi tạo thành công
     */
    boolean prepare(List<Question> questions, boolean shuffleQuestions, boolean shuffleOptions) {
        if (questions == null || questions.isEmpty()) return false;
        boolean restoring = !questionOrder.isEmpty();
        if (index < 0 || index >= questions.size()) return false;
        if (restoring && (!optionOrder.keySet().containsAll(flags)
                || !optionOrder.keySet().containsAll(selections.keySet()))) return false;
        if (!arrange(questions, q -> q.id, questionOrder, shuffleQuestions)) return false;
        Map<String, List<String>> orders = new HashMap<>();
        for (Question question : questions) {
            if (question.options == null || question.options.size() < 2) return false;
            List<String> order = restoring ? optionOrder.get(question.id) : Collections.emptyList();
            if (order == null || !arrange(question.options, o -> o.id, order, shuffleOptions)) return false;
            List<String> ids = new ArrayList<>();
            for (Option option : question.options) {
                if (option.questionId != null && !question.id.equals(option.questionId)) return false;
                ids.add(option.id);
            }
            String selected = selections.get(question.id);
            if (selected != null && !ids.contains(selected)) return false;
            orders.put(question.id, ids);
        }
        if (!restoring) {
            for (Question q : questions) questionOrder.add(q.id);
            optionOrder.putAll(orders);
        }
        return true;
    }

    private static <T> boolean arrange(List<T> items, Function<T, String> idOf,
                                       List<String> order, boolean shuffle) {
        Map<String, T> byId = new HashMap<>();
        for (T item : items) {
            if (item == null) return false;
            String id = idOf.apply(item);
            if (id == null || id.isEmpty() || byId.put(id, item) != null) return false;
        }
        if (order.isEmpty()) {
            if (shuffle) Collections.shuffle(items);
        } else {
            if (order.size() != items.size() || !byId.keySet().containsAll(order)) return false;
            for (int i = 0; i < order.size(); i++) items.set(i, byId.get(order.get(i)));
        }
        return true;
    }

    /**
     * Đồng bộ mốc thời hạn deadline bài thi dựa vào thời gian thực từ máy chủ (Server Clock).
     */
    void syncServerClock(String startedAt, String serverNow, int minutes, long elapsedNow, long wallNow, int currentBoot) {
        Long started = com.example.azotamini.core.utils.DateTimeUtils.parseIsoToEpochMillis(startedAt);
        Long server = com.example.azotamini.core.utils.DateTimeUtils.parseIsoToEpochMillis(serverNow);
        if (started == null || server == null || minutes <= 0) return;
        long remaining = Math.max(0L, Math.min(minutes * 60_000L, started + minutes * 60_000L - server));
        this.startedAt = startedAt;
        this.deadlineMillis = elapsedNow + remaining;
        this.wallDeadlineMillis = wallNow + remaining;
        this.boot = currentBoot;
    }

    /**
     * Tính số mili-giây thời gian làm bài còn lại, đảm bảo chống gian lận thay đổi giờ hệ thống trên thiết bị.
     */
    long remainingMillis(long now, int minutes, long wallNow, int currentBoot) {
        if (wallDeadlineMillis != 0 && (currentBoot != boot || currentBoot < 0)) {
            long remaining = Math.min(minutes * 60_000L, Math.max(0, wallDeadlineMillis - wallNow));
            if (currentBoot < 0 && deadlineMillis > 0) remaining = Math.min(remaining, Math.max(0, deadlineMillis - now));
            deadlineMillis = now + remaining;
            boot = currentBoot;
            return remaining;
        }
        long remaining = remainingMillis(now, minutes);
        if (wallDeadlineMillis == 0) wallDeadlineMillis = wallNow + remaining;
        boot = currentBoot;
        return remaining;
    }

    /**
     * Tính thời gian làm bài còn lại dựa theo mốc deadline đã lưu.
     */
    long remainingMillis(long now, int minutes) {
        if (deadlineMillis == 0) deadlineMillis = now + minutes * 60_000L;
        return Math.max(0, deadlineMillis - now);
    }
}
